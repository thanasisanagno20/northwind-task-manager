// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// Our own class FourDigitYear (package common.validation).
import com.northwind.taskmanager.common.validation.FourDigitYear;
// Our own class MaxCodePoints (package common.validation).
import com.northwind.taskmanager.common.validation.MaxCodePoints;
// Bean Validation: text must not be empty or only spaces.
import jakarta.validation.constraints.NotBlank;
// Bean Validation: value must be present.
import jakarta.validation.constraints.NotNull;

// JDK: a calendar date without time or zone.
import java.time.LocalDate;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

/**
 * Body of {@code PUT /api/tasks/{id}}: a full replacement of the editable fields (FR-22). {@code version} is the
 * version the client edited; a status in the body is ignored because status changes go through PATCH.
 */
public record UpdateTaskRequest(
        // Same rules as when creating.
        @NotBlank @MaxCodePoints(TaskLimits.TITLE_MAX) String title,
        // Description: optional, limited in characters as people see them.
        @MaxCodePoints(TaskLimits.DESCRIPTION_MAX) String description,
        // Validation: must be present.
        @NotNull Priority priority,
        // Validation: must be present.
        @NotNull @FourDigitYear LocalDate dueDate,
        // Validation: must be present.
        @NotNull UUID assigneeId,
        // The version the user was looking at; Long (object) rather than long so that "missing" can be detected as null.
        @NotNull Long version) {

    // Same input cleaning as when creating.
    public UpdateTaskRequest {
        // Trim the title before validation runs.
        title = TaskInputs.normalizeTitle(title);
        // Trim the description; an empty one becomes null.
        description = TaskInputs.normalizeDescription(description);
    }
}
