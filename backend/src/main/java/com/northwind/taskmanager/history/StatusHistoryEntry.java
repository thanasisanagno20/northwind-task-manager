// Package of this file: com.northwind.taskmanager.history.
package com.northwind.taskmanager.history;

// Our own class TaskStatus (package task).
import com.northwind.taskmanager.task.TaskStatus;
// Our own class UserRef (package user).
import com.northwind.taskmanager.user.UserRef;

// JDK: a moment on the timeline (UTC).
import java.time.Instant;

/** One entry of {@code GET /api/tasks/{id}/history}; {@code fromStatus} is {@code null} for the creation entry. */
public record StatusHistoryEntry(long id, TaskStatus fromStatus, TaskStatus toStatus, UserRef changedBy,
                                 Instant changedAt) {

    // Entity -> response object.
    static StatusHistoryEntry from(StatusChange change) {
        // Build the response row from the stored change.
        return new StatusHistoryEntry(change.getId(), change.getFromStatus(), change.getToStatus(),
                UserRef.from(change.getChangedBy()), change.getChangedAt());
    }
}
