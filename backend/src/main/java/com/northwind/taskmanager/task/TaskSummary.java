// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// Our own class UserRef (package user).
import com.northwind.taskmanager.user.UserRef;

// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: a calendar date without time or zone.
import java.time.LocalDate;
// JDK: ordered collection.
import java.util.List;

/**
 * A row of the task list (FR-13). {@code allowedTransitions} is computed for the caller's role (FR-42);
 * {@code version} is what a status change from the row must send back (ADR-009).
 */
// Response object (DTO): its fields are exactly the JSON properties of a list row.
public record TaskSummary(
        long id,
        String title,
        TaskStatus status,
        Priority priority,
        // Serialised as "2026-12-12" (a plain date).
        LocalDate dueDate,
        // True when the due date has passed and the task is not DONE.
        boolean overdue,
        UserRef assignee,
        UserRef createdBy,
        // Serialised as an ISO-8601 UTC timestamp.
        Instant createdAt,
        long version,
        List<TaskStatus> allowedTransitions) {
}
