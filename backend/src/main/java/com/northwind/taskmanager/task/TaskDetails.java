package com.northwind.taskmanager.task;

import com.northwind.taskmanager.user.UserRef;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * A single task: the list fields plus description, last update and the {@code version} a client must send back when
 * editing (ADR-009).
 */
public record TaskDetails(
        long id,
        String title,
        String description,
        TaskStatus status,
        Priority priority,
        LocalDate dueDate,
        boolean overdue,
        UserRef assignee,
        UserRef createdBy,
        Instant createdAt,
        Instant updatedAt,
        long version,
        List<TaskStatus> allowedTransitions) {
}
