package com.northwind.taskmanager.task;

import com.northwind.taskmanager.security.Role;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Task workflow status and the rules for moving between statuses (ADR-006).
 *
 * <pre>
 * TODO -> IN_PROGRESS -> DONE
 *              |  ^
 *              v  |
 *            BLOCKED
 * </pre>
 * An assignee may only take the four arrows above (A-03). An assigner may set any status from any status, for
 * example to reopen a DONE task (A-02). Setting the current status again is never a transition, so the status
 * history only records real changes and a blindly retried request gets a conflict instead of a silent no-op.
 */
public enum TaskStatus {
    TODO,
    IN_PROGRESS,
    BLOCKED,
    DONE;

    private static final Map<TaskStatus, Set<TaskStatus>> ASSIGNEE_TRANSITIONS = Map.of(
            TODO, EnumSet.of(IN_PROGRESS),
            IN_PROGRESS, EnumSet.of(DONE, BLOCKED),
            BLOCKED, EnumSet.of(IN_PROGRESS),
            DONE, EnumSet.noneOf(TaskStatus.class));

    /** Whether a user with {@code role} may move a task from {@code from} to {@code to}. */
    public static boolean canTransition(TaskStatus from, TaskStatus to, Role role) {
        if (from == to) {
            return false;
        }
        return switch (role) {
            case ASSIGNER -> true;
            case ASSIGNEE -> ASSIGNEE_TRANSITIONS.get(from).contains(to);
        };
    }

    /**
     * Statuses a user with {@code role} may move a task to from {@code from}, in workflow order. Sent with every task
     * so the UI offers exactly what the backend will accept (FR-42).
     */
    public static List<TaskStatus> allowedTransitions(TaskStatus from, Role role) {
        return Arrays.stream(values()).filter(to -> canTransition(from, to, role)).toList();
    }
}
