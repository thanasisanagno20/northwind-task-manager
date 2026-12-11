package com.northwind.taskmanager.task;

import java.util.UUID;

/**
 * Optional list filters, combined with AND. {@code assigneeId} only narrows an assigner's view; it can never widen
 * an assignee's (SEC-06).
 */
public record TaskFilter(TaskStatus status, UUID assigneeId) {
}
