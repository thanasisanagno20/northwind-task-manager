// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// Our own class StatusChange (package history).
import com.northwind.taskmanager.history.StatusChange;
// Our own class StatusChangeRepository (package history).
import com.northwind.taskmanager.history.StatusChangeRepository;
// Our own class Caller (package security).
import com.northwind.taskmanager.security.Caller;
// Our own class AppUser (package user).
import com.northwind.taskmanager.user.AppUser;
// Our own class AppUserRepository (package user).
import com.northwind.taskmanager.user.AppUserRepository;
// Our own class AssigneeDirectory (package user).
import com.northwind.taskmanager.user.AssigneeDirectory;
// Spring Security: role check before a method runs.
import org.springframework.security.access.prepost.PreAuthorize;
// Spring: managed bean holding business logic.
import org.springframework.stereotype.Service;
// The object that begins, commits and rolls back transactions.
import org.springframework.transaction.PlatformTransactionManager;
// Annotation form of a transaction: the whole method runs in one.
import org.springframework.transaction.annotation.Transactional;
// Code form of a transaction: we decide exactly which lines run inside it.
import org.springframework.transaction.support.TransactionTemplate;

// JDK: source of the current time, replaceable in tests.
import java.time.Clock;
// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: units of time (days, seconds ...).
import java.time.temporal.ChronoUnit;
// JDK: ordered collection.
import java.util.List;

/**
 * Task use cases with their authorization. Role rules are enforced twice: by path in the security filter chain and
 * here with {@code @PreAuthorize}, so a future entry point that skips the HTTP layer is still protected (SEC-01).
 * Object-level access always goes through {@link #findAccessible(long, Caller)}.
 */
@Service
// Declares the class TaskService.
public class TaskService {

    // Database access for tasks.
    private final TaskRepository taskRepository;
    // Finds a task only if the caller is allowed to see it (otherwise "not found").
    private final TaskAccess taskAccess;
    // Writes the status history rows.
    private final StatusChangeRepository statusChangeRepository;
    // Field userRepository of type AppUserRepository.
    private final AppUserRepository userRepository;
    // Validates who may be assigned.
    private final AssigneeDirectory assigneeDirectory;
    // Converts entities to response objects.
    private final TaskMapper taskMapper;
    // Field clock of type Clock.
    private final Clock clock;
    /** Programmatic transactions for the use cases that must call Keycloak outside a transaction. */
    private final TransactionTemplate writeTransaction;
    // Field readTransaction of type TransactionTemplate.
    private final TransactionTemplate readTransaction;

    // Constructor: Spring injects every collaborator, so the class never creates them itself.
    public TaskService(TaskRepository taskRepository, TaskAccess taskAccess,
                       StatusChangeRepository statusChangeRepository, AppUserRepository userRepository,
                       AssigneeDirectory assigneeDirectory, TaskMapper taskMapper, Clock clock,
                       PlatformTransactionManager transactionManager) {
        // Stores taskRepository in the field taskRepository.
        this.taskRepository = taskRepository;
        // Stores taskAccess in the field taskAccess.
        this.taskAccess = taskAccess;
        // Stores statusChangeRepository in the field statusChangeRepository.
        this.statusChangeRepository = statusChangeRepository;
        // Stores userRepository in the field userRepository.
        this.userRepository = userRepository;
        // Stores assigneeDirectory in the field assigneeDirectory.
        this.assigneeDirectory = assigneeDirectory;
        // Stores taskMapper in the field taskMapper.
        this.taskMapper = taskMapper;
        // Stores clock in the field clock.
        this.clock = clock;
        // A template for read-write work...
        this.writeTransaction = new TransactionTemplate(transactionManager);
        // ...and one flagged read-only (lets the database and Hibernate skip work meant for writes).
        this.readTransaction = new TransactionTemplate(transactionManager);
        // Mark this template read-only.
        this.readTransaction.setReadOnly(true);
    }

    /**
     * Lists the tasks visible to the caller, newest first. The role scope is part of the database query, so an
     * assignee's result never contains another user's task, whatever filter is sent (FR-11, SEC-06).
     */
    // Either role may list; what they see is limited inside the query itself.
    @PreAuthorize("hasAnyRole('ASSIGNER', 'ASSIGNEE')")
    // Runs the method in one database transaction.
    @Transactional(readOnly = true)
    public List<TaskSummary> list(TaskFilter filter, Caller caller) {
        // The "specification" builds the WHERE clause: caller's visibility AND the optional filters.
        return taskRepository.findAll(TaskSpecifications.visibleTo(caller, filter), TaskRepository.NEWEST_FIRST)
                .stream()
                // Entity -> response object (adds the computed "overdue" flag and the allowed transitions).
                .map(task -> taskMapper.toSummary(task, caller.role()))
                .toList();
    }

    // One task by id; throws "not found" if it does not exist OR the caller may not see it.
    @PreAuthorize("hasAnyRole('ASSIGNER', 'ASSIGNEE')")
    // Runs the method in one database transaction.
    @Transactional(readOnly = true)
    public TaskDetails get(long taskId, Caller caller) {
        // Gives back taskMapper.toDetails(findAccessible(taskId, caller), caller....
        return taskMapper.toDetails(findAccessible(taskId, caller), caller.role());
    }

    /**
     * Creates a task in TODO, created by the caller now (FR-20, FR-21, FR-44). The assignee must hold the assignee
     * role and must not be the caller (A-05). The first history entry ({@code null -> TODO}) is written in the
     * same transaction as the task (BON-03).
     *
     * <p>Not one transaction on purpose: the assignee is validated against Keycloak first, without holding a database
     * connection, and only the insert runs in a transaction. The directory guarantees the assignee's
     * {@code app_user} row exists, so the foreign key holds even for someone who has never logged in.
     */
    @PreAuthorize("hasRole('ASSIGNER')")
    public TaskDetails create(CreateTaskRequest request, Caller caller) {
        // First the (possibly slow) Keycloak check, with no database connection held.
        assigneeDirectory.requireAssignable(request.assigneeId(), caller);
        // Then one short transaction: task row + first history row succeed or fail together.
        return writeTransaction.execute(status -> {
            // Local value now: now().
            Instant now = now();
            // getReferenceById makes a lightweight proxy with just the id; no SELECT is needed for a foreign key.
            AppUser creator = userRepository.getReferenceById(caller.id());
            // Create and store the new task (status TODO, creation time now).
            Task task = taskRepository.save(Task.create(request.title(), request.description(), request.priority(),
                    request.dueDate(), userRepository.getReferenceById(request.assigneeId()), creator, now));
            // History entry "nothing -> TODO", done by the creator.
            statusChangeRepository.save(StatusChange.creation(task, creator, now));
            // Gives back taskMapper.toDetails(task, caller.role()).
            return taskMapper.toDetails(task, caller.role());
        });
    }

    /**
     * Replaces the editable fields of a task, including reassignment (FR-22).
     *
     * <p>Order of checks: 404 (task not accessible), then 409 (stale version), then 400 (new assignee not
     * assignable). The assignee check needs the stored task to know whether the assignee changes at all, so it
     * cannot run with the other 400 body checks; it also needs Keycloak, so it is done last and between two short
     * transactions instead of inside one. The second transaction repeats the version check, and Hibernate's
     * {@code @Version} catches anything that slips between them.
     *
     * <p>The assignee is validated only when it changes, so editing an old task whose assignee has since lost the
     * role does not force a reassignment. The client's {@code version} is compared explicitly: copying fields onto a
     * freshly loaded entity would otherwise silently overwrite a newer version (ADR-009).
     */
    @PreAuthorize("hasRole('ASSIGNER')")
    public TaskDetails update(long taskId, UpdateTaskRequest request, Caller caller) {
        // Transaction 1 (read-only): load the task, check access and version, and see whether the assignee changes.
        boolean assigneeChanges = Boolean.TRUE.equals(readTransaction.execute(status -> {
            // Local value task: findCurrentVersion(taskId, request.version(), caller).
            Task task = findCurrentVersion(taskId, request.version(), caller);
            // Gives back !task.getAssignee().getId().equals(request.assigneeId()).
            return !task.getAssignee().getId().equals(request.assigneeId());
        }));
        // Outside any transaction: ask Keycloak only when a different assignee was chosen.
        if (assigneeChanges) {
            // Reject (400) an assignee who is the caller or lacks the assignee role.
            assigneeDirectory.requireAssignable(request.assigneeId(), caller);
        }
        // Transaction 2: reload, re-check the version (it may have changed meanwhile) and save the edit.
        return writeTransaction.execute(status -> {
            // Local value task: findCurrentVersion(taskId, request.version(), caller).
            Task task = findCurrentVersion(taskId, request.version(), caller);
            // Copy the editable fields onto the loaded task; Hibernate writes the changes at commit.
            task.edit(request.title(), request.description(), request.priority(), request.dueDate(),
                    userRepository.getReferenceById(request.assigneeId()), now());
            // Flush so the response carries the incremented version the client must send next time.
            taskRepository.flush();
            // Gives back taskMapper.toDetails(task, caller.role()).
            return taskMapper.toDetails(task, caller.role());
        });
    }

    /**
     * Changes the status of a task (FR-26, FR-32). Ownership is checked before the transition, so an assignee aiming
     * at a foreign task gets 404 and never learns that task's status from a 409 (check order in architecture.md §6).
     * The client's version is compared next, so a change made from a stale screen gets 409 instead of silently
     * overwriting a newer one (ADR-009); only then is the transition checked. The version is bumped on success, so an
     * edit form opened before the change gets 409 on save.
     */
    @PreAuthorize("hasAnyRole('ASSIGNER', 'ASSIGNEE')")
    // Runs the method in one database transaction.
    @Transactional
    public TaskDetails changeStatus(long taskId, ChangeStatusRequest request, Caller caller) {
        // 404 if not visible, 409 if the client's version is old.
        Task task = findCurrentVersion(taskId, request.version(), caller);
        // Remember the old status for the history row.
        TaskStatus from = task.getStatus();
        // Local value now: now().
        Instant now = now();
        // The entity itself enforces the transition rules and throws if the move is not allowed.
        task.changeStatus(request.status(), caller.role(), now);
        // Same transaction as the change: a failed history insert rolls the status change back, and vice versa.
        statusChangeRepository.save(
                StatusChange.transition(task, from, userRepository.getReferenceById(caller.id()), now));
        // Force the UPDATE now so the version number in the response is the new one.
        taskRepository.flush();
        // Gives back taskMapper.toDetails(task, caller.role()).
        return taskMapper.toDetails(task, caller.role());
    }

    /** Deletes a task; its history and comments go with it through the database cascade (FR-23, A-09). */
    @PreAuthorize("hasRole('ASSIGNER')")
    // Runs the method in one database transaction.
    @Transactional
    public void delete(long taskId, Caller caller) {
        // Looking it up first gives a clean 404 for an unknown id.
        taskRepository.delete(findAccessible(taskId, caller));
    }

    // All reads of a single task go through here so the visibility rule cannot be forgotten.
    private Task findAccessible(long taskId, Caller caller) {
        // Gives back taskAccess.require(taskId, caller).
        return taskAccess.require(taskId, caller);
    }

    // Same, plus the optimistic-locking check against the version the client last saw.
    private Task findCurrentVersion(long taskId, long expectedVersion, Caller caller) {
        // Local value task: findAccessible(taskId, caller).
        Task task = findAccessible(taskId, caller);
        // Condition: task.getVersion() != expectedVersion.
        if (task.getVersion() != expectedVersion) {
            // Stops with the error StaleTaskVersionException(taskId).
            throw new StaleTaskVersionException(taskId);
        }
        // Gives the value of task back to the caller.
        return task;
    }

    /**
     * PostgreSQL keeps microseconds, the JVM clock may carry nanoseconds; truncating keeps the instant returned on
     * create identical to what later reads return, and milliseconds are plenty for ordering tasks.
     */
    private Instant now() {
        // Gives back clock.instant().truncatedTo(ChronoUnit.MILLIS).
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }
}
