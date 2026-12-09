package com.northwind.taskmanager.task;

import com.northwind.taskmanager.user.UserRef;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** A row of the task list (FR-13). {@code allowedTransitions} is computed for the caller's role (FR-42). */
public record TaskSummary(
        long id,
        String title,
        TaskStatus status,
        Priority priority,
        LocalDate dueDate,
        boolean overdue,
        UserRef assignee,
        UserRef createdBy,
        Instant createdAt,
        List<TaskStatus> allowedTransitions) {
}
