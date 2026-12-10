// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// Our own class FourDigitYear (package common.validation).
import com.northwind.taskmanager.common.validation.FourDigitYear;
// Our own class MaxCodePoints (package common.validation).
import com.northwind.taskmanager.common.validation.MaxCodePoints;
// Validation rules: "not blank" for text, "not null" for any value.
import jakarta.validation.constraints.NotBlank;
// Bean Validation: value must be present.
import jakarta.validation.constraints.NotNull;

// JDK: a calendar date without time or zone.
import java.time.LocalDate;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

/**
 * Body of {@code POST /api/tasks}. Only client-editable fields exist here: status, creator and timestamps sent by a
 * client are unknown properties and therefore ignored (SEC-06). A past due date is allowed so a late task can still
 * be recorded; it simply shows as overdue.
 */
public record CreateTaskRequest(
        // Required, not only spaces, at most 200 characters (counted as Unicode code points, so emoji count once).
        @NotBlank @MaxCodePoints(TaskLimits.TITLE_MAX) String title,
        // Optional, at most 5000 characters.
        @MaxCodePoints(TaskLimits.DESCRIPTION_MAX) String description,
        // Required: LOW, MEDIUM or HIGH (any other text gives a 400).
        @NotNull Priority priority,
        // Required date; the year must have four digits (rejects years like 20261).
        @NotNull @FourDigitYear LocalDate dueDate,
        // Required: who should do the task (validated against Keycloak in the service).
        @NotNull UUID assigneeId) {

    // "Compact constructor": runs when the record is created from JSON, before validation, and cleans the input.
    public CreateTaskRequest {
        // Trim the title before validation runs.
        title = TaskInputs.normalizeTitle(title);
        // Trim the description; an empty one becomes null.
        description = TaskInputs.normalizeDescription(description);
    }
}
