// Package of this file: com.northwind.taskmanager.history.
package com.northwind.taskmanager.history;

// Imports: JsonPath (reads values out of a JSON text), test base, demo users, MockMvc and Hamcrest matchers.
import com.jayway.jsonpath.JsonPath;
// Our own class AbstractIntegrationTest (package support).
import com.northwind.taskmanager.support.AbstractIntegrationTest;
// Our own class TestUser (package support).
import com.northwind.taskmanager.support.TestUser;
// Our own class TaskStatus (package task).
import com.northwind.taskmanager.task.TaskStatus;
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
// Hamcrest: collection has this size.
import static org.hamcrest.Matchers.hasSize;
// Hamcrest: value is null.
import static org.hamcrest.Matchers.nullValue;
// MockMvc: builds a DELETE request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
// MockMvc: builds a GET request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
// MockMvc: builds a PATCH request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
// MockMvc: builds a POST request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
// MockMvc: assert on a JSON field.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
// MockMvc: assert on the HTTP status.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// End-to-end tests of the status history endpoint: real HTTP-shaped calls through the whole application and a real database.
class StatusHistoryIntegrationTest extends AbstractIntegrationTest {

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: BON-03: creating a task records null -> TODO by the creator
    @DisplayName("BON-03: creating a task records null -> TODO by the creator")
    // Creating a task writes the first history line: from nothing (null) to TODO, by the creator.
    void creationIsRecorded() throws Exception {
        // Arrange: Alice creates a task for Bob.
        long id = createTaskFor(TestUser.BOB);

        // Alice reads the status history of the task.
        history(TestUser.ALICE, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").isNumber())
                .andExpect(jsonPath("$[0].fromStatus").value(nullValue()))
                .andExpect(jsonPath("$[0].toStatus").value("TODO"))
                .andExpect(jsonPath("$[0].changedBy.username").value("alice"))
                .andExpect(jsonPath("$[0].changedBy.fullName").value("Alice Anderson"))
                .andExpect(jsonPath("$[0].changedAt").isString());
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: BON-03: every status change is recorded with its actor, oldest first
    @DisplayName("BON-03: every status change is recorded with its actor, oldest first")
    // Several changes by different people: the history lists them oldest first, each with its actor.
    void statusChangesAreRecordedOldestFirst() throws Exception {
        // Local value id: createTaskFor(TestUser.BOB).
        long id = createTaskFor(TestUser.BOB);
        // Bob moves it forward twice; Alice (assigner) then reopens it to TODO.
        changeStatus(TestUser.BOB, id, "IN_PROGRESS").andExpect(status().isOk());
        // Bob asks to change the task status to DONE.
        changeStatus(TestUser.BOB, id, "DONE").andExpect(status().isOk());
        // Alice asks to change the task status to TODO.
        changeStatus(TestUser.ALICE, id, "TODO").andExpect(status().isOk());

        // Bob reads the status history of the task.
        history(TestUser.BOB, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].fromStatus").value(contains(null, "TODO", "IN_PROGRESS", "DONE")))
                .andExpect(jsonPath("$[*].toStatus").value(contains("TODO", "IN_PROGRESS", "DONE", "TODO")))
                .andExpect(jsonPath("$[*].changedBy.username").value(contains("alice", "bob", "bob", "alice")));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: BON-03: a rejected transition leaves no history entry
    @DisplayName("BON-03: a rejected transition leaves no history entry")
    // TODO -> DONE is illegal for an assignee: the API answers 409 and writes no history.
    void rejectedTransitionIsNotRecorded() throws Exception {
        // Local value id: createTaskFor(TestUser.BOB).
        long id = createTaskFor(TestUser.BOB);

        // Bob asks to change the task status to DONE.
        changeStatus(TestUser.BOB, id, "DONE").andExpect(status().isConflict());

        // Alice reads the status history of the task.
        history(TestUser.ALICE, id).andExpect(jsonPath("$", hasSize(1)));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: SEC-05: an assignee gets 404 for a foreign task's history; missing tasks are 404 for ever...
    @DisplayName("SEC-05: an assignee gets 404 for a foreign task's history; missing tasks are 404 for everyone")
    // History uses the same visibility as the task: Bob cannot see Carol's task (404, not 403, so its existence is not revealed).
    void historyFollowsTaskVisibility() throws Exception {
        // Local value carolsTask: fixtures.insertTask(TestUser.CAROL, TaskStatus.TODO).
        long carolsTask = fixtures.insertTask(TestUser.CAROL, TaskStatus.TODO);

        // Bob reads the status history of the task.
        history(TestUser.BOB, carolsTask)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/not-found"));
        // Carol reads the status history of the task.
        history(TestUser.CAROL, carolsTask).andExpect(status().isOk());
        // A task that does not exist is 404 for everyone.
        history(TestUser.ALICE, 999_999).andExpect(status().isNotFound());
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A-09: deleting a task deletes its history
    @DisplayName("A-09: deleting a task deletes its history")
    // Deleting the task deletes its history rows too.
    void historyIsDeletedWithTask() throws Exception {
        // Local value id: createTaskFor(TestUser.BOB).
        long id = createTaskFor(TestUser.BOB);

        // Calls DELETE "/api/tasks/{id}", id as ALICE.
        mockMvc.perform(delete("/api/tasks/{id}", id).with(TestUser.ALICE.token()))
                .andExpect(status().isNoContent());

        // Checks that jdbc.queryForObject("select count(*) fr... is zero.
        assertThat(jdbc.queryForObject("select count(*) from task_status_history", Integer.class)).isZero();
    }

    // Helper: Alice creates a task through the API for the given assignee and returns its id.
    private long createTaskFor(TestUser assignee) throws Exception {
        // Call the API and keep the JSON answer.
        String body = mockMvc.perform(post("/api/tasks").with(TestUser.ALICE.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"History","priority":"LOW","dueDate":"2026-12-20","assigneeId":"%s"}"""
                                .formatted(assignee.id())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        // Read the "id" field from the JSON response.
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    // Helper: PATCH the status. It sends the task's current version (read from the database) so the call is never stale.
    private ResultActions changeStatus(TestUser user, long id, String target) throws Exception {
        // Calls PATCH "/api/tasks/{id}/status", id.
        return mockMvc.perform(patch("/api/tasks/{id}/status", id).with(user.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"%s\",\"version\":%d}".formatted(target, fixtures.versionOf(id))));
    }

    // Helper: GET a task's history as the given user.
    private ResultActions history(TestUser user, long id) throws Exception {
        // Gives back mockMvc.perform(get("/api/tasks/{id}/history", id).with(use....
        return mockMvc.perform(get("/api/tasks/{id}/history", id).with(user.token()));
    }
}
