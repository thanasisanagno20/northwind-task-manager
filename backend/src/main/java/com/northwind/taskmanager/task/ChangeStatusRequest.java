package com.northwind.taskmanager.task;

import jakarta.validation.constraints.NotNull;

/**
 * Body of {@code PATCH /api/tasks/{id}/status}: a command on the status sub-resource, deliberately plain JSON rather
 * than a JSON merge patch. It carries only the status, so an assignee cannot touch any other field (API3).
 */
public record ChangeStatusRequest(@NotNull TaskStatus status) {
}
