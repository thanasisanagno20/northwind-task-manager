package com.northwind.taskmanager.task;

import com.northwind.taskmanager.security.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TaskTest {

    private static final Instant CREATED = Instant.parse("2026-12-09T10:15:00Z");
    private static final Instant LATER = Instant.parse("2026-12-09T11:00:00Z");

    @Test
    @DisplayName("FR-44/FR-21: a new task starts in TODO with server-supplied creation time")
    void newTaskStartsInTodo() {
        Task task = newTask();

        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(task.getCreatedAt()).isEqualTo(CREATED);
        assertThat(task.getUpdatedAt()).isEqualTo(CREATED);
        assertThat(task.getVersion()).isZero();
    }

    @Test
    @DisplayName("FR-32: an allowed transition changes the status and the update time")
    void allowedTransitionIsApplied() {
        Task task = newTask();

        task.changeStatus(TaskStatus.IN_PROGRESS, Role.ASSIGNEE, LATER);

        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(task.getUpdatedAt()).isEqualTo(LATER);
    }

    @Test
    @DisplayName("FR-41: a forbidden transition is refused, names the allowed targets and changes nothing")
    void forbiddenTransitionIsRefused() {
        Task task = newTask();

        assertThatThrownBy(() -> task.changeStatus(TaskStatus.DONE, Role.ASSIGNEE, LATER))
                .isInstanceOfSatisfying(InvalidStatusTransitionException.class, exception -> {
                    assertThat(exception.getMessage())
                            .isEqualTo("Cannot change status from TODO to DONE. Allowed from TODO: IN_PROGRESS.");
                    assertThat(exception.getAllowedTransitions()).containsExactly(TaskStatus.IN_PROGRESS);
                });
        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(task.getUpdatedAt()).isEqualTo(CREATED);
    }

    private static Task newTask() {
        return Task.create("Prepare deck", null, Priority.HIGH, LocalDate.of(2026, 12, 12), null, null, CREATED);
    }
}
