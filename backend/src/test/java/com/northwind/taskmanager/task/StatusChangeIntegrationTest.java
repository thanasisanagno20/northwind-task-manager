// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// Imports: test base, demo users, MockMvc/Hamcrest helpers.
import com.northwind.taskmanager.support.AbstractIntegrationTest;
// Our own class TestUser (package support).
import com.northwind.taskmanager.support.TestUser;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// OpenAPI or Spring: a content type such as application/json (see usage).
import org.springframework.http.MediaType;
// Spring test: result of a MockMvc call to assert on.
import org.springframework.test.web.servlet.ResultActions;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;
// Hamcrest: collection contains these items in order.
import static org.hamcrest.Matchers.contains;
// Hamcrest: text contains a substring.
import static org.hamcrest.Matchers.containsString;
// Hamcrest: collection is empty.
import static org.hamcrest.Matchers.empty;
// Hamcrest: negates a matcher.
import static org.hamcrest.Matchers.not;
// MockMvc: builds a PATCH request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
// MockMvc: builds a PUT request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
// MockMvc: assert on a JSON field.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
// MockMvc: assert on the HTTP status.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// End-to-end tests of PATCH /api/tasks/{id}/status: the workflow rules plus the check order (ownership, version, transition).
class StatusChangeIntegrationTest extends AbstractIntegrationTest {

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: FR-32: an assignee moves their own task along an allowed transition
    @DisplayName("FR-32: an assignee moves their own task along an allowed transition")
    // Bob moves his TODO task to IN_PROGRESS: 200, the version goes 0 -> 1 and the next allowed moves are listed.
    void assigneeAdvancesOwnTask() throws Exception {
        // Local value id: fixtures.insertTask(TestUser.BOB, TaskStatus.TODO).
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);

        // Bob asks to change the task status to IN_PROGRESS.
        changeStatus(TestUser.BOB, id, "IN_PROGRESS")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.allowedTransitions", contains("BLOCKED", "DONE")));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: FR-41: an assignee skipping a step gets 409 naming the current status and allowed targets
    @DisplayName("FR-41: an assignee skipping a step gets 409 naming the current status and allowed targets")
    // TODO -> DONE is refused with 409; the body names the current status and the allowed targets, and nothing changes.
    void assigneeCannotSkipToDone() throws Exception {
        // Local value id: fixtures.insertTask(TestUser.BOB, TaskStatus.TODO).
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);

        // Bob asks to change the task status to DONE.
        changeStatus(TestUser.BOB, id, "DONE")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/invalid-status-transition"))
                .andExpect(jsonPath("$.detail")
                        .value("Cannot change status from TODO to DONE. Allowed from TODO: IN_PROGRESS."))
                .andExpect(jsonPath("$.currentStatus").value("TODO"))
                .andExpect(jsonPath("$.allowedTransitions", contains("IN_PROGRESS")));
        // Checks that fixtures.statusOf(id) equals TaskStatus.TODO.
        assertThat(fixtures.statusOf(id)).isEqualTo(TaskStatus.TODO);
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A-03: an assignee cannot reopen a DONE task
    @DisplayName("A-03: an assignee cannot reopen a DONE task")
    // A DONE task cannot be reopened by an assignee; no moves are allowed.
    void assigneeCannotReopen() throws Exception {
        // Local value id: fixtures.insertTask(TestUser.BOB, TaskStatus.DONE).
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.DONE);

        // Bob asks to change the task status to TODO.
        changeStatus(TestUser.BOB, id, "TODO")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.allowedTransitions", empty()));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: FR-26/A-02: an assigner may reopen a DONE task
    @DisplayName("FR-26/A-02: an assigner may reopen a DONE task")
    // An assigner can reopen a DONE task and then has every other status available.
    void assignerReopensDoneTask() throws Exception {
        // Local value id: fixtures.insertTask(TestUser.CAROL, TaskStatus.DONE).
        long id = fixtures.insertTask(TestUser.CAROL, TaskStatus.DONE);

        // Alice asks to change the task status to TODO.
        changeStatus(TestUser.ALICE, id, "TODO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.allowedTransitions", contains("IN_PROGRESS", "BLOCKED", "DONE")));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: ADR-006: setting the current status again is a 409, also for an assigner
    @DisplayName("ADR-006: setting the current status again is a 409, also for an assigner")
    // Setting the status a task already has is a 409 for everyone.
    void sameStatusIsRejected() throws Exception {
        // Local value id: fixtures.insertTask(TestUser.BOB, TaskStatus.BLOCKED).
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.BLOCKED);

        // Alice asks to change the task status to BLOCKED.
        changeStatus(TestUser.ALICE, id, "BLOCKED").andExpect(status().isConflict());
        // Bob asks to change the task status to BLOCKED.
        changeStatus(TestUser.BOB, id, "BLOCKED").andExpect(status().isConflict());
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: SEC-05: a foreign task answers 404 before the transition check, leaking no status
    @DisplayName("SEC-05: a foreign task answers 404 before the transition check, leaking no status")
    // Bob tries a change on Carol's task: 404 comes first and the answer reveals nothing about Carol's task (no "DONE" in the message).
    void foreignTaskIsNotFoundEvenForInvalidTransition() throws Exception {
        // Local value carolsDoneTask: fixtures.insertTask(TestUser.CAROL, TaskStatus.DONE).
        long carolsDoneTask = fixtures.insertTask(TestUser.CAROL, TaskStatus.DONE);

        // Bob asks to change the task status to TODO.
        changeStatus(TestUser.BOB, carolsDoneTask, "TODO")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/not-found"))
                .andExpect(jsonPath("$.detail", not(containsString("DONE"))));
        // Checks that fixtures.statusOf(carolsDoneTask) equals TaskStatus.DONE.
        assertThat(fixtures.statusOf(carolsDoneTask)).isEqualTo(TaskStatus.DONE);
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A missing task answers 404
    @DisplayName("A missing task answers 404")
    // A non-existent task: 404.
    void missingTask() throws Exception {
        // Alice asks to change the task status to DONE.
        changeStatus(TestUser.ALICE, 999_999, "DONE").andExpect(status().isNotFound());
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-12: a missing status is a 400
    @DisplayName("NFR-12: a missing status is a 400")
    // An empty body is a 400.
    void missingStatusIsRejected() throws Exception {
        // Local value id: fixtures.insertTask(TestUser.BOB, TaskStatus.TODO).
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);

        // Calls PATCH "/api/tasks/{id}/status", id as BOB.
        mockMvc.perform(patch("/api/tasks/{id}/status", id).with(TestUser.BOB.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: ADR-009: a stale version on a status change is a 409 that changes nothing and writes no h...
    @DisplayName("ADR-009: a stale version on a status change is a 409 that changes nothing and writes no history")
    // Alice changes the status (version becomes 1); a second change that still says version 0 gets 409, with no status change and no new history row.
    void staleVersionIsRejected() throws Exception {
        // Local value id: fixtures.insertTask(TestUser.BOB, TaskStatus.TODO).
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);
        // Alice asks to change the task status to IN_PROGRESS.
        changeStatus(TestUser.ALICE, id, "IN_PROGRESS").andExpect(status().isOk());
        // Local value historyRows: jdbc.queryForObject("select count(*) from task_status_history", Long.....
        long historyRows = jdbc.queryForObject("select count(*) from task_status_history", Long.class);

        // Alice asks to change the task status to BLOCKED.
        changeStatus(TestUser.ALICE, id, "BLOCKED", 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/concurrent-modification"));

        // Checks that fixtures.statusOf(id) equals TaskStatus.IN_PROGRESS.
        assertThat(fixtures.statusOf(id)).isEqualTo(TaskStatus.IN_PROGRESS);
        // Checks that fixtures.versionOf(id) equals 1.
        assertThat(fixtures.versionOf(id)).isEqualTo(1);
        // Assertion: assertThat(jdbc.queryForObject("select count(*) from task_status_history", Long...
        assertThat(jdbc.queryForObject("select count(*) from task_status_history", Long.class))
                .isEqualTo(historyRows);
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: ADR-009: the current version is accepted and the response carries the incremented one
    @DisplayName("ADR-009: the current version is accepted and the response carries the incremented one")
    // With the right version each change succeeds and the version increments (1 then 2).
    void currentVersionIsAccepted() throws Exception {
        // Local value id: fixtures.insertTask(TestUser.BOB, TaskStatus.TODO).
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);

        // Bob asks to change the task status to IN_PROGRESS.
        changeStatus(TestUser.BOB, id, "IN_PROGRESS", 0)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1));
        // Bob asks to change the task status to DONE.
        changeStatus(TestUser.BOB, id, "DONE", 1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(2));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: Check order: a foreign task is 404 and a stale version 409 before the transition check
    @DisplayName("Check order: a foreign task is 404 and a stale version 409 before the transition check")
    // Order of checks: ownership (404) first, then the version (409), then the transition rule.
    void versionPrecedesTransitionButFollowsOwnership() throws Exception {
        // Local value carolsTask: fixtures.insertTask(TestUser.CAROL, TaskStatus.TODO).
        long carolsTask = fixtures.insertTask(TestUser.CAROL, TaskStatus.TODO);
        // Local value bobsTask: fixtures.insertTask(TestUser.BOB, TaskStatus.TODO).
        long bobsTask = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);

        // Bob asks to change the task status to IN_PROGRESS.
        changeStatus(TestUser.BOB, carolsTask, "IN_PROGRESS", 99).andExpect(status().isNotFound());
        // Bob asks to change the task status to DONE.
        changeStatus(TestUser.BOB, bobsTask, "DONE", 99)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/concurrent-modification"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-12: a missing version is a 400 on the version field
    @DisplayName("NFR-12: a missing version is a 400 on the version field")
    // The version is required: without it the answer is a 400 on field "version".
    void missingVersionIsRejected() throws Exception {
        // Local value id: fixtures.insertTask(TestUser.BOB, TaskStatus.TODO).
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);

        // Calls PATCH "/api/tasks/{id}/status", id as BOB.
        mockMvc.perform(patch("/api/tasks/{id}/status", id).with(TestUser.BOB.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("version"));
        // Checks that fixtures.statusOf(id) equals TaskStatus.TODO.
        assertThat(fixtures.statusOf(id)).isEqualTo(TaskStatus.TODO);
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: ADR-009: a status change bumps the version, so an edit form opened before it gets 409
    @DisplayName("ADR-009: a status change bumps the version, so an edit form opened before it gets 409")
    // A status change bumps the version, so an edit form that was opened earlier (version 0) is refused with 409 when saved.
    void statusChangeInvalidatesOpenEditForm() throws Exception {
        // Local value id: fixtures.insertTask(TestUser.BOB, TaskStatus.TODO).
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);
        // Bob asks to change the task status to IN_PROGRESS.
        changeStatus(TestUser.BOB, id, "IN_PROGRESS").andExpect(status().isOk());

        // Calls PUT "/api/tasks/{id}", id as ALICE.
        mockMvc.perform(put("/api/tasks/{id}", id).with(TestUser.ALICE.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Edited","priority":"LOW","dueDate":"2026-12-20",
                                 "assigneeId":"%s","version":0}""".formatted(TestUser.BOB.id())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/concurrent-modification"));
    }

    // Helper: PATCH with the task's CURRENT version read from the database.
    private ResultActions changeStatus(TestUser caller, long taskId, String status) throws Exception {
        // Calls PATCH "/api/tasks/{id}/status", taskId.
        return mockMvc.perform(patch("/api/tasks/{id}/status", taskId).with(caller.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"%s\",\"version\":%d}".formatted(status, currentVersion(taskId))));
    }

    /** The stored version, or 0 for a task that does not exist (the request must still be well-formed). */
    // Helper: the stored version, or 0 for a missing task so that the request is still well-formed.
    private long currentVersion(long taskId) {
        // Read a value straight from the database to check what was stored.
        return jdbc.queryForList("select version from task where id = ?", Long.class, taskId)
                .stream().findFirst().orElse(0L);
    }

    // Helper: PATCH with an explicit version (to simulate stale or wrong ones).
    private ResultActions changeStatus(TestUser caller, long taskId, String status, Object version) throws Exception {
        // Calls PATCH "/api/tasks/{id}/status", taskId.
        return mockMvc.perform(patch("/api/tasks/{id}/status", taskId).with(caller.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"%s\",\"version\":%s}".formatted(status, version)));
    }
}
