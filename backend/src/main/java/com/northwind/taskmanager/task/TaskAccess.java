package com.northwind.taskmanager.task;

import com.northwind.taskmanager.security.Caller;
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

    public Task require(long taskId, Caller caller) {
        return taskRepository.findOne(TaskSpecifications.hasId(taskId).and(TaskSpecifications.visibleTo(caller)))
                .orElseThrow(() -> new TaskNotFoundException(taskId));
    }
}
