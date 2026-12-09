package com.northwind.taskmanager.task;

import com.northwind.taskmanager.security.Caller;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Task use cases with their authorization. Role rules are enforced twice: by path in the security filter chain and
 * here with {@code @PreAuthorize}, so a future entry point that skips the HTTP layer is still protected (SEC-01).
 * Object-level access always goes through {@link #findAccessible(long, Caller)}.
 */
@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final TaskMapper taskMapper;

    public TaskService(TaskRepository taskRepository, TaskMapper taskMapper) {
        this.taskRepository = taskRepository;
        this.taskMapper = taskMapper;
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
     * The single object-level authorization check (ADR-005): an assigner may access any task, an assignee only tasks
     * assigned to them. Missing and foreign tasks both end in {@link TaskNotFoundException} (404).
     */
    private Task findAccessible(long taskId, Caller caller) {
        return taskRepository.findOne(TaskSpecifications.hasId(taskId).and(TaskSpecifications.visibleTo(caller)))
                .orElseThrow(() -> new TaskNotFoundException(taskId));
    }
}
