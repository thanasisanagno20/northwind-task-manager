package com.northwind.taskmanager.task;

import com.northwind.taskmanager.user.UserRef;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * A single task: the list fields plus description, last update and the {@code version} a client must send back when
 * editing (ADR-009).
 */
// Response object for GET /api/tasks/{id} and for create/update/status-change responses.
public record TaskDetails(
        long id,
        String title,
        // May be null/empty: the description is optional.
        String description,
        TaskStatus status,
        Priority priority,
        LocalDate dueDate,
        boolean overdue,
        UserRef assignee,
        UserRef createdBy,
        Instant createdAt,
        // When the task was last changed (edit or status change).
        Instant updatedAt,
        // Optimistic-lock version: send it back with PUT and PATCH.
        long version,
        List<TaskStatus> allowedTransitions) {
}
