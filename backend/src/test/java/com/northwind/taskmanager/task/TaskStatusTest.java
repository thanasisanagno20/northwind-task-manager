package com.northwind.taskmanager.task;

import com.northwind.taskmanager.security.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.northwind.taskmanager.task.TaskStatus.BLOCKED;
import static com.northwind.taskmanager.task.TaskStatus.DONE;
import static com.northwind.taskmanager.task.TaskStatus.IN_PROGRESS;
import static com.northwind.taskmanager.task.TaskStatus.TODO;
import static org.assertj.core.api.Assertions.assertThat;

class TaskStatusTest {

    /** Every (from, to, role) combination, written out so the table itself is the specification. */
    @ParameterizedTest(name = "{2}: {0} -> {1} allowed={3}")
    @DisplayName("FR-41/A-02/A-03: transition rules for every (from, to, role) combination")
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
    void canTransition(TaskStatus from, TaskStatus to, Role role, boolean expected) {
        assertThat(TaskStatus.canTransition(from, to, role)).isEqualTo(expected);
    }

    @Test
    @DisplayName("FR-42: allowed transitions for an assignee follow the workflow arrows")
    void assigneeAllowedTransitions() {
        assertThat(TaskStatus.allowedTransitions(TODO, Role.ASSIGNEE)).containsExactly(IN_PROGRESS);
        assertThat(TaskStatus.allowedTransitions(IN_PROGRESS, Role.ASSIGNEE)).containsExactly(BLOCKED, DONE);
        assertThat(TaskStatus.allowedTransitions(BLOCKED, Role.ASSIGNEE)).containsExactly(IN_PROGRESS);
        assertThat(TaskStatus.allowedTransitions(DONE, Role.ASSIGNEE)).isEmpty();
    }

    @Test
    @DisplayName("FR-42/A-02: an assigner may move to every other status, including reopening DONE")
    void assignerAllowedTransitions() {
        assertThat(TaskStatus.allowedTransitions(DONE, Role.ASSIGNER)).containsExactly(TODO, IN_PROGRESS, BLOCKED);
        assertThat(TaskStatus.allowedTransitions(TODO, Role.ASSIGNER)).containsExactly(IN_PROGRESS, BLOCKED, DONE);
    }
}
