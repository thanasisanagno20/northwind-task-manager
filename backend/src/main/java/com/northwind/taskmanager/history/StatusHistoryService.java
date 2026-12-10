package com.northwind.taskmanager.history;

// Our own class Caller (package security).
import com.northwind.taskmanager.security.Caller;
// Our own class TaskAccess (package task).
import com.northwind.taskmanager.task.TaskAccess;
// Spring Security: role check before a method runs.
import org.springframework.security.access.prepost.PreAuthorize;
// Spring: managed bean holding business logic.
import org.springframework.stereotype.Service;
// Spring: the whole method runs in one transaction.
import org.springframework.transaction.annotation.Transactional;

// JDK: ordered collection.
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
