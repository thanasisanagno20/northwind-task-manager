package com.northwind.taskmanager.history;

import com.northwind.taskmanager.security.Caller;
import com.northwind.taskmanager.task.TaskAccess;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Reads a task's status history. The rows themselves are written by {@code TaskService}, in the same transaction as
 * the change they describe, so the history can never disagree with the task.
 */
@Service
public class StatusHistoryService {

    private final TaskAccess taskAccess;
    private final StatusChangeRepository repository;

    StatusHistoryService(TaskAccess taskAccess, StatusChangeRepository repository) {
        this.taskAccess = taskAccess;
        this.repository = repository;
    }

    /** Same visibility as the task itself: an assignee asking for a foreign task's history gets 404 (SEC-05). */
    @PreAuthorize("hasAnyRole('ASSIGNER', 'ASSIGNEE')")
    @Transactional(readOnly = true)
    public List<StatusHistoryEntry> historyOf(long taskId, Caller caller) {
        // Throws "not found" if the task is missing or not visible; the result itself is not needed.
        taskAccess.require(taskId, caller);
        return repository.findByTaskIdOrderByChangedAtAscIdAsc(taskId).stream()
                .map(StatusHistoryEntry::from)
                .toList();
    }
}
