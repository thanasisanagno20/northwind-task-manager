// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

/**
 * Optional list filters, combined with AND. {@code assigneeId} only narrows an assigner's view; it can never widen
 * an assignee's (SEC-06).
 */
// A null component means "do not filter by this".
public record TaskFilter(TaskStatus status, UUID assigneeId) {
}
