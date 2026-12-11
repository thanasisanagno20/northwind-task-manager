// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// Our own class Role (package security).
import com.northwind.taskmanager.security.Role;

// JDK: helpers for arrays.
import java.util.Arrays;
// JDK: efficient set of enum values.
import java.util.EnumSet;
// JDK: ordered collection.
import java.util.List;
// JDK: key to value collection.
import java.util.Map;
// JDK: collection without duplicates.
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
    // The declaration order is also the display order of the allowed transitions sent to the UI.
    TODO,
    IN_PROGRESS,
    BLOCKED,
    DONE;

    // The assignee's state machine: for each current status, the set of statuses they may move to.
    // DONE has an empty set: an assignee can never move a finished task.
    // EnumSet is a very compact and fast Set specialised for enum values.
    private static final Map<TaskStatus, Set<TaskStatus>> ASSIGNEE_TRANSITIONS = Map.of(
            TODO, EnumSet.of(IN_PROGRESS),
            IN_PROGRESS, EnumSet.of(DONE, BLOCKED),
            BLOCKED, EnumSet.of(IN_PROGRESS),
            DONE, EnumSet.noneOf(TaskStatus.class));

    /** Whether a user with {@code role} may move a task from {@code from} to {@code to}. */
    public static boolean canTransition(TaskStatus from, TaskStatus to, Role role) {
        // "Moving" to the status it already has is not a transition, for any role.
        if (from == to) {
            // Answers false to the caller.
            return false;
        }
        // A switch expression: it must cover every Role value, so adding a role later breaks the build until handled.
        return switch (role) {
            // An assigner may go anywhere (including reopening DONE).
            case ASSIGNER -> true;
            // An assignee may only follow the arrows in the map above.
            case ASSIGNEE -> ASSIGNEE_TRANSITIONS.get(from).contains(to);
        };
    }

    /**
     * Statuses a user with {@code role} may move a task to from {@code from}, in workflow order. Sent with every task
     * so the UI offers exactly what the backend will accept (FR-42).
     */
    public static List<TaskStatus> allowedTransitions(TaskStatus from, Role role) {
        // Try every status as a target and keep those canTransition accepts: one source of truth for the rules.
        return Arrays.stream(values()).filter(to -> canTransition(from, to, role)).toList();
    }
}
