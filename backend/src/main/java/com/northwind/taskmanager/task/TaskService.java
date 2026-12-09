package com.northwind.taskmanager.task;

import com.northwind.taskmanager.security.Caller;
import com.northwind.taskmanager.user.AppUserRepository;
import com.northwind.taskmanager.user.AssigneeDirectory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final AppUserRepository userRepository;
    private final AssigneeDirectory assigneeDirectory;
    private final TaskMapper taskMapper;
    private final Clock clock;

    public TaskService(TaskRepository taskRepository, AppUserRepository userRepository,
                       AssigneeDirectory assigneeDirectory, TaskMapper taskMapper, Clock clock) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.assigneeDirectory = assigneeDirectory;
        this.taskMapper = taskMapper;
        this.clock = clock;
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
     * role and must not be the caller (A-05); it is validated against Keycloak, which also mirrors the assignee into
     * {@code app_user} so the foreign key holds even if they have never logged in.
     */
    @PreAuthorize("hasRole('ASSIGNER')")
    @Transactional
    public TaskDetails create(CreateTaskRequest request, Caller caller) {
        assigneeDirectory.requireAssignable(request.assigneeId(), caller);
        Task task = Task.create(request.title(), request.description(), request.priority(), request.dueDate(),
                userRepository.getReferenceById(request.assigneeId()), userRepository.getReferenceById(caller.id()),
                now());
        return taskMapper.toDetails(taskRepository.save(task), caller.role());
    }

    /**
     * Replaces the editable fields of a task, including reassignment (FR-22).
     *
     * <p>The assignee is validated only when it changes, so editing an old task whose assignee has since lost the
     * role does not force a reassignment. The client's {@code version} is compared explicitly: copying fields onto a
     * freshly loaded entity would otherwise silently overwrite a newer version (ADR-009).
     */
    @PreAuthorize("hasRole('ASSIGNER')")
    @Transactional
    public TaskDetails update(long taskId, UpdateTaskRequest request, Caller caller) {
        Task task = findAccessible(taskId, caller);
        if (!task.getAssignee().getId().equals(request.assigneeId())) {
            assigneeDirectory.requireAssignable(request.assigneeId(), caller);
        }
        if (task.getVersion() != request.version()) {
            throw new StaleTaskVersionException(taskId);
        }
        task.edit(request.title(), request.description(), request.priority(), request.dueDate(),
                userRepository.getReferenceById(request.assigneeId()), now());
        // Flush so the response carries the incremented version the client must send next time.
        taskRepository.flush();
        return taskMapper.toDetails(task, caller.role());
    }

    /**
     * Changes the status of a task (FR-26, FR-32). Ownership is checked before the transition, so an assignee aiming
     * at a foreign task gets 404 and never learns that task's status from a 409 (check order in architecture.md §6).
     * The version is bumped, so an edit form opened before the change gets 409 on save.
     */
    @PreAuthorize("hasAnyRole('ASSIGNER', 'ASSIGNEE')")
    @Transactional
    public TaskDetails changeStatus(long taskId, ChangeStatusRequest request, Caller caller) {
        Task task = findAccessible(taskId, caller);
        task.changeStatus(request.status(), caller.role(), now());
        taskRepository.flush();
        return taskMapper.toDetails(task, caller.role());
    }

    /** Deletes a task; its history and comments go with it through the database cascade (FR-23, A-09). */
    @PreAuthorize("hasRole('ASSIGNER')")
    @Transactional
    public void delete(long taskId, Caller caller) {
        taskRepository.delete(findAccessible(taskId, caller));
    }

    /**
     * The single object-level authorization check (ADR-005): an assigner may access any task, an assignee only tasks
     * assigned to them. Missing and foreign tasks both end in {@link TaskNotFoundException} (404).
     */
    private Task findAccessible(long taskId, Caller caller) {
        return taskRepository.findOne(TaskSpecifications.hasId(taskId).and(TaskSpecifications.visibleTo(caller)))
                .orElseThrow(() -> new TaskNotFoundException(taskId));
    }

    /**
     * PostgreSQL keeps microseconds, the JVM clock may carry nanoseconds; truncating keeps the instant returned on
     * create identical to what later reads return, and milliseconds are plenty for ordering tasks.
     */
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }
}
