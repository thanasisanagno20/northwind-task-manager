package com.northwind.taskmanager.task;

// JDK: ordered collection.
import java.util.List;
// JDK: ways to collect a stream into a result.
import java.util.stream.Collectors;

/**
 * The requested status change is not allowed for the caller's role (FR-41). Thrown only after the ownership check, so
 * its message can never describe a task the caller is not allowed to see.
 */
// Mapped to HTTP 409 "invalid-status-transition"; the extra fields below are copied into the error body.
public class InvalidStatusTransitionException extends RuntimeException {

    private final TaskStatus currentStatus;
    private final List<TaskStatus> allowedTransitions;

    public InvalidStatusTransitionException(TaskStatus currentStatus, TaskStatus requestedStatus,
                                            List<TaskStatus> allowedTransitions) {
        // Human-readable message, e.g. "Cannot change status from DONE to TODO. Allowed from DONE: none."
        super("Cannot change status from %s to %s. Allowed from %s: %s.".formatted(
                currentStatus, requestedStatus, currentStatus, describe(allowedTransitions)));
        this.currentStatus = currentStatus;
        // Defensive copy: later changes to the caller's list cannot alter this exception.
        this.allowedTransitions = List.copyOf(allowedTransitions);
    }

    public TaskStatus getCurrentStatus() {
        return currentStatus;
    }

    public List<TaskStatus> getAllowedTransitions() {
        return allowedTransitions;
    }

    // "none", or "IN_PROGRESS, DONE" (comma separated names).
    private static String describe(List<TaskStatus> statuses) {
        return statuses.isEmpty()
                ? "none"
                : statuses.stream().map(TaskStatus::name).collect(Collectors.joining(", "));
    }
}
