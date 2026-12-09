package com.northwind.taskmanager.task;

import com.northwind.taskmanager.common.validation.FourDigitYear;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Body of {@code PUT /api/tasks/{id}}: a full replacement of the editable fields (FR-22). {@code version} is the
 * version the client edited; a status in the body is ignored because status changes go through PATCH.
 */
public record UpdateTaskRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 5000) String description,
        @NotNull Priority priority,
        @NotNull @FourDigitYear LocalDate dueDate,
        @NotNull UUID assigneeId,
        @NotNull Long version) {

    public UpdateTaskRequest {
        title = TaskInputs.normalizeTitle(title);
        description = TaskInputs.normalizeDescription(description);
    }
}
