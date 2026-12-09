package com.northwind.taskmanager.history;

import com.northwind.taskmanager.task.TaskStatus;
import com.northwind.taskmanager.user.UserRef;

import java.time.Instant;

/** One entry of {@code GET /api/tasks/{id}/history}; {@code fromStatus} is {@code null} for the creation entry. */
public record StatusHistoryEntry(long id, TaskStatus fromStatus, TaskStatus toStatus, UserRef changedBy,
                                 Instant changedAt) {

    // Entity -> response object.
    static StatusHistoryEntry from(StatusChange change) {
        return new StatusHistoryEntry(change.getId(), change.getFromStatus(), change.getToStatus(),
                UserRef.from(change.getChangedBy()), change.getChangedAt());
    }
}
