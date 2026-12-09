package com.northwind.taskmanager.task;

import com.northwind.taskmanager.common.validation.FourDigitYear;
import com.northwind.taskmanager.common.validation.MaxCodePoints;
// Validation rules: "not blank" for text, "not null" for any value.
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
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
        title = TaskInputs.normalizeTitle(title);
        description = TaskInputs.normalizeDescription(description);
    }
}
