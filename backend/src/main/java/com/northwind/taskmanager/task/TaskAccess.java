package com.northwind.taskmanager.task;

// Our own class Caller (package security).
import com.northwind.taskmanager.security.Caller;
// Spring: generic managed bean.
import org.springframework.stereotype.Component;

/**
 * The single object-level authorization check (ADR-005, SEC-05): an assigner may access any task, an assignee only
 * tasks assigned to them. Missing and foreign tasks both end in {@link TaskNotFoundException} (404), so an assignee
 * cannot tell them apart. Used for the task itself and for its sub-resources (history, comments).
 *
 * <p>Must be called inside a transaction; the returned entity is managed.
 */
@Component
public class TaskAccess {

    private final TaskRepository taskRepository;

    TaskAccess(TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    // Returns the task only when it exists AND is visible to the caller; otherwise the same "not found" for both cases.
    // This is what protects against "BOLA": guessing another user's task id reveals nothing.
    public Task require(long taskId, Caller caller) {
        // One query: WHERE id = ? [AND assignee_id = caller] (the second part only for assignees).
        return taskRepository.findOne(TaskSpecifications.hasId(taskId).and(TaskSpecifications.visibleTo(caller)))
                .orElseThrow(() -> new TaskNotFoundException(taskId));
    }
}
