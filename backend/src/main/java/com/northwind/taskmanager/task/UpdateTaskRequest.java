package com.northwind.taskmanager.task;

import com.northwind.taskmanager.common.validation.FourDigitYear;
import com.northwind.taskmanager.common.validation.MaxCodePoints;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Body of {@code PUT /api/tasks/{id}}: a full replacement of the editable fields (FR-22). {@code version} is the
 * version the client edited; a status in the body is ignored because status changes go through PATCH.
 */
public record UpdateTaskRequest(
        // Same rules as when creating.
        @NotBlank @MaxCodePoints(TaskLimits.TITLE_MAX) String title,
        @MaxCodePoints(TaskLimits.DESCRIPTION_MAX) String description,
        @NotNull Priority priority,
        @NotNull @FourDigitYear LocalDate dueDate,
        @NotNull UUID assigneeId,
        // The version the user was looking at; Long (object) rather than long so that "missing" can be detected as null.
        @NotNull Long version) {

    // Same input cleaning as when creating.
    public UpdateTaskRequest {
        title = TaskInputs.normalizeTitle(title);
        description = TaskInputs.normalizeDescription(description);
    }
}
