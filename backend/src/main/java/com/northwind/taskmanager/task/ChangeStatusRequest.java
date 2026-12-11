// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// Bean Validation: value must be present.
import jakarta.validation.constraints.NotNull;

/**
 * Body of {@code PATCH /api/tasks/{id}/status}: a command on the status sub-resource, deliberately plain JSON rather
 * than a JSON merge patch. It carries only the target status and the {@code version} the client saw, so an assignee
 * cannot touch any other field (API3) and a stale screen cannot overwrite a newer change (lost update, ADR-009).
 */
// Both fields are required; an unknown status text or a missing version gives HTTP 400.
public record ChangeStatusRequest(@NotNull TaskStatus status, @NotNull Long version) {
}
