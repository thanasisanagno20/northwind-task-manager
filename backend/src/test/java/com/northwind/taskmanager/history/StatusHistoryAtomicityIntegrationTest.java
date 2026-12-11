// Package of this file: com.northwind.taskmanager.history.
package com.northwind.taskmanager.history;

// Imports: test base, demo users, JUnit, the exception we simulate, MockMvc helpers, Mockito.
import com.northwind.taskmanager.support.AbstractIntegrationTest;
// Our own class TestUser (package support).
import com.northwind.taskmanager.support.TestUser;
// Our own class TaskStatus (package task).
import com.northwind.taskmanager.task.TaskStatus;
// JUnit: runs before every test.
import org.junit.jupiter.api.BeforeEach;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// Spring: a database constraint was violated.
import org.springframework.dao.DataIntegrityViolationException;
// OpenAPI or Spring: a content type such as application/json (see usage).
import org.springframework.http.MediaType;
// Spring test: replaces a bean with a Mockito mock.
import org.springframework.test.context.bean.override.mockito.MockitoBean;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;
// Mockito: matches any argument.
import static org.mockito.ArgumentMatchers.any;
// Mockito: define a mock's answer.
import static org.mockito.Mockito.when;
// MockMvc: builds a PATCH request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
// MockMvc: builds a POST request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
// MockMvc: assert on the HTTP status.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The history insert and the task change share one transaction (BON-03, architecture.md §8): when writing the history
 * row fails, the task change must be rolled back too. Uses its own application context with a failing repository.
 */
// Proves atomicity: either the task change AND its history line are saved, or neither is.
class StatusHistoryAtomicityIntegrationTest extends AbstractIntegrationTest {

    // Replace the history repository with a mock that we make fail.
    @MockitoBean
    // Field statusChangeRepository of type StatusChangeRepository.
    private StatusChangeRepository statusChangeRepository;

    // Before each test: any attempt to save a history row throws a database error.
    @BeforeEach
    void failHistoryWrites() {
        // Programs the mock: when(statusChangeRepository.save(any())).thenThrow(new DataIntegrityV...
        when(statusChangeRepository.save(any())).thenThrow(new DataIntegrityViolationException("history write failed"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: BON-03: a failed history insert on create leaves no task behind
    @DisplayName("BON-03: a failed history insert on create leaves no task behind")
    // Create path: the task insert succeeds but the history insert fails.
    void createIsRolledBack() throws Exception {
        // Alice creates a task as normal.
        mockMvc.perform(post("/api/tasks").with(TestUser.ALICE.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Atomic","priority":"LOW","dueDate":"2026-12-20","assigneeId":"%s"}"""
                                .formatted(TestUser.BOB.id())))
                // The client sees a 500...
                .andExpect(status().isInternalServerError());

        // ...and the task row was rolled back: the table is empty.
        assertThat(jdbc.queryForObject("select count(*) from task", Integer.class)).isZero();
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: BON-03: a failed history insert on a status change keeps the old status and version
    @DisplayName("BON-03: a failed history insert on a status change keeps the old status and version")
    // Test: status change is rolled back.
    void statusChangeIsRolledBack() throws Exception {
        // Status-change path: a TODO task exists (version 0).
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);

        // Bob moves it to IN_PROGRESS; the history write fails.
        mockMvc.perform(patch("/api/tasks/{id}/status", id).with(TestUser.BOB.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"IN_PROGRESS\",\"version\":0}"))
                .andExpect(status().isInternalServerError());

        // The status is still TODO and the version unchanged (0): the whole change was rolled back.
        assertThat(fixtures.statusOf(id)).isEqualTo(TaskStatus.TODO);
        // Checks that jdbc.queryForObject("select version fro... is zero.
        assertThat(jdbc.queryForObject("select version from task where id = ?", Long.class, id)).isZero();
    }
}
