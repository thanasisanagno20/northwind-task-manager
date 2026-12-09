package com.northwind.taskmanager.task;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class TaskTest {

    @Test
    @DisplayName("FR-44/FR-21: a new task starts in TODO with server-supplied creation time")
    void newTaskStartsInTodo() {
        Instant now = Instant.parse("2026-12-09T10:15:00Z");

        Task task = Task.create("Prepare deck", null, Priority.HIGH, LocalDate.of(2026, 12, 12), null, null, now);

        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(task.getCreatedAt()).isEqualTo(now);
        assertThat(task.getUpdatedAt()).isEqualTo(now);
        assertThat(task.getVersion()).isZero();
    }
}
