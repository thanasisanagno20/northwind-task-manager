package com.northwind.taskmanager.task;

import java.util.List;
import java.util.stream.Collectors;

/**
 * The requested status change is not allowed for the caller's role (FR-41). Thrown only after the ownership check, so
 * its message can never describe a task the caller is not allowed to see.
 */
public class InvalidStatusTransitionException extends RuntimeException {

    private final TaskStatus currentStatus;
    private final List<TaskStatus> allowedTransitions;

    public InvalidStatusTransitionException(TaskStatus currentStatus, TaskStatus requestedStatus,
                                            List<TaskStatus> allowedTransitions) {
        super("Cannot change status from %s to %s. Allowed from %s: %s.".formatted(
                currentStatus, requestedStatus, currentStatus, describe(allowedTransitions)));
        this.currentStatus = currentStatus;
        this.allowedTransitions = List.copyOf(allowedTransitions);
    }

    public TaskStatus getCurrentStatus() {
        return currentStatus;
    }

    public List<TaskStatus> getAllowedTransitions() {
        return allowedTransitions;
    }

    private static String describe(List<TaskStatus> statuses) {
        return statuses.isEmpty()
                ? "none"
                : statuses.stream().map(TaskStatus::name).collect(Collectors.joining(", "));
    }
}
