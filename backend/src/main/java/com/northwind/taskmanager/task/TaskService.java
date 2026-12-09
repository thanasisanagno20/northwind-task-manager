package com.northwind.taskmanager.task;

import com.northwind.taskmanager.history.StatusChange;
import com.northwind.taskmanager.history.StatusChangeRepository;
import com.northwind.taskmanager.security.Caller;
import com.northwind.taskmanager.user.AppUser;
import com.northwind.taskmanager.user.AppUserRepository;
import com.northwind.taskmanager.user.AssigneeDirectory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Task use cases with their authorization. Role rules are enforced twice: by path in the security filter chain and
 * here with {@code @PreAuthorize}, so a future entry point that skips the HTTP layer is still protected (SEC-01).
 * Object-level access always goes through {@link #findAccessible(long, Caller)}.
 */
@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final TaskAccess taskAccess;
    private final StatusChangeRepository statusChangeRepository;
    private final AppUserRepository userRepository;
    private final AssigneeDirectory assigneeDirectory;
    private final TaskMapper taskMapper;
    private final Clock clock;
    /** Programmatic transactions for the use cases that must call Keycloak outside a transaction. */
    private final TransactionTemplate writeTransaction;
    private final TransactionTemplate readTransaction;

    public TaskService(TaskRepository taskRepository, TaskAccess taskAccess,
                       StatusChangeRepository statusChangeRepository, AppUserRepository userRepository,
                       AssigneeDirectory assigneeDirectory, TaskMapper taskMapper, Clock clock,
                       PlatformTransactionManager transactionManager) {
        this.taskRepository = taskRepository;
        this.taskAccess = taskAccess;
        this.statusChangeRepository = statusChangeRepository;
        this.userRepository = userRepository;
        this.assigneeDirectory = assigneeDirectory;
        this.taskMapper = taskMapper;
        this.clock = clock;
        this.writeTransaction = new TransactionTemplate(transactionManager);
        this.readTransaction = new TransactionTemplate(transactionManager);
        this.readTransaction.setReadOnly(true);
    }

    /**
     * Lists the tasks visible to the caller, newest first. The role scope is part of the database query, so an
     * assignee's result never contains another user's task, whatever filter is sent (FR-11, SEC-06).
     */
    @PreAuthorize("hasAnyRole('ASSIGNER', 'ASSIGNEE')")
    @Transactional(readOnly = true)
    public List<TaskSummary> list(TaskFilter filter, Caller caller) {
        return taskRepository.findAll(TaskSpecifications.visibleTo(caller, filter), TaskRepository.NEWEST_FIRST)
                .stream()
                .map(task -> taskMapper.toSummary(task, caller.role()))
                .toList();
    }

    @PreAuthorize("hasAnyRole('ASSIGNER', 'ASSIGNEE')")
    @Transactional(readOnly = true)
    public TaskDetails get(long taskId, Caller caller) {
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
        assigneeDirectory.requireAssignable(request.assigneeId(), caller);
        return writeTransaction.execute(status -> {
            Instant now = now();
            AppUser creator = userRepository.getReferenceById(caller.id());
            Task task = taskRepository.save(Task.create(request.title(), request.description(), request.priority(),
                    request.dueDate(), userRepository.getReferenceById(request.assigneeId()), creator, now));
            statusChangeRepository.save(StatusChange.creation(task, creator, now));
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
        boolean assigneeChanges = Boolean.TRUE.equals(readTransaction.execute(status -> {
            Task task = findCurrentVersion(taskId, request.version(), caller);
            return !task.getAssignee().getId().equals(request.assigneeId());
        }));
        if (assigneeChanges) {
            assigneeDirectory.requireAssignable(request.assigneeId(), caller);
        }
        return writeTransaction.execute(status -> {
            Task task = findCurrentVersion(taskId, request.version(), caller);
            task.edit(request.title(), request.description(), request.priority(), request.dueDate(),
                    userRepository.getReferenceById(request.assigneeId()), now());
            // Flush so the response carries the incremented version the client must send next time.
            taskRepository.flush();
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
    @Transactional
    public TaskDetails changeStatus(long taskId, ChangeStatusRequest request, Caller caller) {
        Task task = findCurrentVersion(taskId, request.version(), caller);
        TaskStatus from = task.getStatus();
        Instant now = now();
        task.changeStatus(request.status(), caller.role(), now);
        // Same transaction as the change: a failed history insert rolls the status change back, and vice versa.
        statusChangeRepository.save(
                StatusChange.transition(task, from, userRepository.getReferenceById(caller.id()), now));
        taskRepository.flush();
        return taskMapper.toDetails(task, caller.role());
    }

    /** Deletes a task; its history and comments go with it through the database cascade (FR-23, A-09). */
    @PreAuthorize("hasRole('ASSIGNER')")
    @Transactional
    public void delete(long taskId, Caller caller) {
        taskRepository.delete(findAccessible(taskId, caller));
    }

    private Task findAccessible(long taskId, Caller caller) {
        return taskAccess.require(taskId, caller);
    }

    private Task findCurrentVersion(long taskId, long expectedVersion, Caller caller) {
        Task task = findAccessible(taskId, caller);
        if (task.getVersion() != expectedVersion) {
            throw new StaleTaskVersionException(taskId);
        }
        return task;
    }

    /**
     * PostgreSQL keeps microseconds, the JVM clock may carry nanoseconds; truncating keeps the instant returned on
     * create identical to what later reads return, and milliseconds are plenty for ordering tasks.
     */
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }
}
