package com.northwind.taskmanager.task;

// Imports: the role enum and test tools.
import com.northwind.taskmanager.security.Role;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;

// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: a calendar date without time or zone.
import java.time.LocalDate;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;
// AssertJ: asserts the thrown exception.
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Unit tests of the Task entity's own rules (no database): creation defaults and status transitions.
class TaskTest {

    // Two fixed points in time, so results are predictable.
    private static final Instant CREATED = Instant.parse("2026-12-09T10:15:00Z");
    private static final Instant LATER = Instant.parse("2026-12-09T11:00:00Z");

    @Test
    @DisplayName("FR-44/FR-21: a new task starts in TODO with server-supplied creation time")
    // A new task is TODO, stamped with the given time, and starts at version 0.
    void newTaskStartsInTodo() {
        Task task = newTask();

        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(task.getCreatedAt()).isEqualTo(CREATED);
        assertThat(task.getUpdatedAt()).isEqualTo(CREATED);
        assertThat(task.getVersion()).isZero();
    }

    @Test
    @DisplayName("FR-32: an allowed transition changes the status and the update time")
    // TODO -> IN_PROGRESS is allowed for an assignee: the status and update time change.
    void allowedTransitionIsApplied() {
        Task task = newTask();

        task.changeStatus(TaskStatus.IN_PROGRESS, Role.ASSIGNEE, LATER);

        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(task.getUpdatedAt()).isEqualTo(LATER);
    }

    @Test
    @DisplayName("FR-41: a forbidden transition is refused, names the allowed targets and changes nothing")
    // TODO -> DONE is not allowed: an exception explains which moves are allowed, and the task stays unchanged.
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

    // Helper: a valid new task created at CREATED.
    private static Task newTask() {
        return Task.create("Prepare deck", null, Priority.HIGH, LocalDate.of(2026, 12, 12), null, null, CREATED);
    }
}
