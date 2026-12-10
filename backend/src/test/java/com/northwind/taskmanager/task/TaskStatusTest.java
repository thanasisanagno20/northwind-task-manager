// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// Imports: the role, JUnit parameterized tests, and static imports of the four statuses for short code.
import com.northwind.taskmanager.security.Role;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// JUnit: runs the same test with several inputs.
import org.junit.jupiter.params.ParameterizedTest;
// JUnit: inputs written inline as CSV rows.
import org.junit.jupiter.params.provider.CsvSource;

// Our own class BLOCKED (package task.TaskStatus).
import static com.northwind.taskmanager.task.TaskStatus.BLOCKED;
// Our own class DONE (package task.TaskStatus).
import static com.northwind.taskmanager.task.TaskStatus.DONE;
// Our own class IN_PROGRESS (package task.TaskStatus).
import static com.northwind.taskmanager.task.TaskStatus.IN_PROGRESS;
// Our own class TODO (package task.TaskStatus).
import static com.northwind.taskmanager.task.TaskStatus.TODO;
// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;

// Unit tests of the status workflow rules, with no Spring and no database.
class TaskStatusTest {

    /** Every (from, to, role) combination, written out so the table itself is the specification. */
    // One test run per CSV line below; the name pattern prints role, from, to and the expectation.
    @ParameterizedTest(name = "{2}: {0} -> {1} allowed={3}")
    // Readable test name in reports: FR-41/A-02/A-03: transition rules for every (from, to, role) combination
    @DisplayName("FR-41/A-02/A-03: transition rules for every (from, to, role) combination")
    // The full truth table: from, to, role, allowed? (4 statuses x 4 x 2 roles = 32 rows).
    @CsvSource(textBlock = """
            TODO,        TODO,        ASSIGNEE, false
            TODO,        IN_PROGRESS, ASSIGNEE, true
            TODO,        BLOCKED,     ASSIGNEE, false
            TODO,        DONE,        ASSIGNEE, false
            IN_PROGRESS, TODO,        ASSIGNEE, false
            IN_PROGRESS, IN_PROGRESS, ASSIGNEE, false
            IN_PROGRESS, BLOCKED,     ASSIGNEE, true
            IN_PROGRESS, DONE,        ASSIGNEE, true
            BLOCKED,     TODO,        ASSIGNEE, false
            BLOCKED,     IN_PROGRESS, ASSIGNEE, true
            BLOCKED,     BLOCKED,     ASSIGNEE, false
            BLOCKED,     DONE,        ASSIGNEE, false
            DONE,        TODO,        ASSIGNEE, false
            DONE,        IN_PROGRESS, ASSIGNEE, false
            DONE,        BLOCKED,     ASSIGNEE, false
            DONE,        DONE,        ASSIGNEE, false
            TODO,        TODO,        ASSIGNER, false
            TODO,        IN_PROGRESS, ASSIGNER, true
            TODO,        BLOCKED,     ASSIGNER, true
            TODO,        DONE,        ASSIGNER, true
            IN_PROGRESS, TODO,        ASSIGNER, true
            IN_PROGRESS, IN_PROGRESS, ASSIGNER, false
            IN_PROGRESS, BLOCKED,     ASSIGNER, true
            IN_PROGRESS, DONE,        ASSIGNER, true
            BLOCKED,     TODO,        ASSIGNER, true
            BLOCKED,     IN_PROGRESS, ASSIGNER, true
            BLOCKED,     BLOCKED,     ASSIGNER, false
            BLOCKED,     DONE,        ASSIGNER, true
            DONE,        TODO,        ASSIGNER, true
            DONE,        IN_PROGRESS, ASSIGNER, true
            DONE,        BLOCKED,     ASSIGNER, true
            DONE,        DONE,        ASSIGNER, false
            """)
    // Checks each table row against the real rule.
    void canTransition(TaskStatus from, TaskStatus to, Role role, boolean expected) {
        // Checks that TaskStatus.canTransition(from, to, role) equals expected.
        assertThat(TaskStatus.canTransition(from, to, role)).isEqualTo(expected);
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: FR-42: allowed transitions for an assignee follow the workflow arrows
    @DisplayName("FR-42: allowed transitions for an assignee follow the workflow arrows")
    // For an assignee: TODO->IN_PROGRESS; IN_PROGRESS->BLOCKED/DONE; BLOCKED->IN_PROGRESS; nothing from DONE.
    void assigneeAllowedTransitions() {
        // Checks that TaskStatus.allowedTransitions(TODO, Rol... is exactly IN_PROGRESS.
        assertThat(TaskStatus.allowedTransitions(TODO, Role.ASSIGNEE)).containsExactly(IN_PROGRESS);
        // Checks that TaskStatus.allowedTransitions(IN_PROGRE... is exactly BLOCKED, DONE.
        assertThat(TaskStatus.allowedTransitions(IN_PROGRESS, Role.ASSIGNEE)).containsExactly(BLOCKED, DONE);
        // Checks that TaskStatus.allowedTransitions(BLOCKED, ... is exactly IN_PROGRESS.
        assertThat(TaskStatus.allowedTransitions(BLOCKED, Role.ASSIGNEE)).containsExactly(IN_PROGRESS);
        // Checks that TaskStatus.allowedTransitions(DONE, Rol... is empty.
        assertThat(TaskStatus.allowedTransitions(DONE, Role.ASSIGNEE)).isEmpty();
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: FR-42/A-02: an assigner may move to every other status, including reopening DONE
    @DisplayName("FR-42/A-02: an assigner may move to every other status, including reopening DONE")
    // An assigner may move to any other status, including reopening a DONE task.
    void assignerAllowedTransitions() {
        // Checks that TaskStatus.allowedTransitions(DONE, Rol... is exactly TODO, IN_PROGRESS, BLOCKED.
        assertThat(TaskStatus.allowedTransitions(DONE, Role.ASSIGNER)).containsExactly(TODO, IN_PROGRESS, BLOCKED);
        // Checks that TaskStatus.allowedTransitions(TODO, Rol... is exactly IN_PROGRESS, BLOCKED, DONE.
        assertThat(TaskStatus.allowedTransitions(TODO, Role.ASSIGNER)).containsExactly(IN_PROGRESS, BLOCKED, DONE);
    }
}
