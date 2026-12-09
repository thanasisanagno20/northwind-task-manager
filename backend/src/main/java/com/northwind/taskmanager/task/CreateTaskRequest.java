package com.northwind.taskmanager.task;

import com.northwind.taskmanager.common.validation.FourDigitYear;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Body of {@code POST /api/tasks}. Only client-editable fields exist here: status, creator and timestamps sent by a
 * client are unknown properties and therefore ignored (SEC-06). A past due date is allowed so a late task can still
 * be recorded; it simply shows as overdue.
 */
public record CreateTaskRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 5000) String description,
        @NotNull Priority priority,
        @NotNull @FourDigitYear LocalDate dueDate,
        @NotNull UUID assigneeId) {

    public CreateTaskRequest {
        title = TaskInputs.normalizeTitle(title);
        description = TaskInputs.normalizeDescription(description);
    }
}
