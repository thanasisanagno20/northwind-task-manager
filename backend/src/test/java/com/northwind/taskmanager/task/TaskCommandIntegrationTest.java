// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// Imports: JsonPath, test base, demo users, the Keycloak outage exception, Mockito and MockMvc helpers.
import com.jayway.jsonpath.JsonPath;
// Our own class AbstractIntegrationTest (package support).
import com.northwind.taskmanager.support.AbstractIntegrationTest;
// Our own class TestUser (package support).
import com.northwind.taskmanager.support.TestUser;
// Our own class KeycloakUnavailableException (package user).
import com.northwind.taskmanager.user.KeycloakUnavailableException;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// OpenAPI or Spring: a content type such as application/json (see usage).
import org.springframework.http.MediaType;
// Spring test: result of a MockMvc call to assert on.
import org.springframework.test.web.servlet.ResultActions;

// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: ordered collection.
import java.util.List;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;
// Mockito: define a mock's answer.
import static org.mockito.Mockito.when;
// MockMvc: builds a DELETE request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
// MockMvc: builds a GET request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
// MockMvc: builds a POST request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
// MockMvc: builds a PUT request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
// Spring test: check or set a header.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
// MockMvc: assert on a JSON field.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
// MockMvc: assert on the HTTP status.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// End-to-end tests of writing tasks: create, update and delete.
class TaskCommandIntegrationTest extends AbstractIntegrationTest {

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: FR-20/FR-21/FR-44/SEC-06: a new task is TODO with server-set creator and time; client val...
    @DisplayName("FR-20/FR-21/FR-44/SEC-06: a new task is TODO with server-set creator and time; client values ignored")
    // The client tries to set status, creator, creation time and version; all of that is ignored: the server decides (TODO, Alice, now, version 0).
    void createSetsServerFields() throws Exception {
        // Local value before: Instant.now().minusMillis(1).
        Instant before = Instant.now().minusMillis(1);

        // Create a task as Alice (the title has spaces around it to check trimming).
        String body = createTask("""
                {"title":"  Prepare sprint review deck ","description":"Slides","priority":"HIGH",
                 "dueDate":"2026-12-20","assigneeId":"%s",
                 "status":"DONE","createdBy":"%s","createdAt":"2001-01-01T00:00:00Z","version":7}"""
                .formatted(TestUser.BOB.id(), TestUser.CAROL.id()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/tasks/1"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Prepare sprint review deck"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.assignee.username").value("bob"))
                .andExpect(jsonPath("$.createdBy.username").value("alice"))
                .andReturn().getResponse().getContentAsString();

        // The creation time is "now" (between the moment before the call and after), not the 2001 date the client sent.
        Instant createdAt = Instant.parse(JsonPath.read(body, "$.createdAt"));
        // Assertion: assertThat(createdAt).isBetween(before, Instant.now())
        assertThat(createdAt).isBetween(before, Instant.now());
        // Calls GET "/api/tasks/1" as ALICE.
        mockMvc.perform(get("/api/tasks/1").with(TestUser.ALICE.token()))
                .andExpect(jsonPath("$.createdAt").value(createdAt.toString()));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: FR-20: an assignee who never logged in can be assigned (mirrored from Keycloak)
    @DisplayName("FR-20: an assignee who never logged in can be assigned (mirrored from Keycloak)")
    // Dave has never logged in, yet can be assigned: he is fetched from Keycloak and saved on demand.
    void createForAssigneeWhoNeverLoggedIn() throws Exception {
        // Send a create-task request as Dave.
        createTask(validCreateBody(TestUser.DAVE.id()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assignee.fullName").value("Dave Davis"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A-05: assigning a task to yourself is rejected with a field error
    @DisplayName("A-05: assigning a task to yourself is rejected with a field error")
    // Alice cannot assign a task to herself: 400 on assigneeId.
    void selfAssignmentIsRejected() throws Exception {
        // Send a create-task request as Alice.
        createTask(validCreateBody(TestUser.ALICE.id()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/validation-error"))
                .andExpect(jsonPath("$.errors[0].field").value("assigneeId"))
                .andExpect(jsonPath("$.errors[0].message").value("cannot assign a task to yourself"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: FR-27: a user without the assignee role cannot be assigned
    @DisplayName("FR-27: a user without the assignee role cannot be assigned")
    // A user without the assignee role is refused and no task is created.
    void nonAssigneeIsRejected() throws Exception {
        // Send a create-task request as Norole.
        createTask(validCreateBody(TestUser.NOROLE.id()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("assigneeId"))
                .andExpect(jsonPath("$.errors[0].message").value("must be a user with the assignee role"));
        // Checks that jdbc.queryForObject("select count(*) fr... is zero.
        assertThat(jdbc.queryForObject("select count(*) from task", Integer.class)).isZero();
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-12: a blank title is rejected
    @DisplayName("NFR-12: a blank title is rejected")
    // A blank title is a 400.
    void blankTitleIsRejected() throws Exception {
        // Send a create-task request.
        createTask("""
                {"title":"   ","priority":"HIGH","dueDate":"2026-12-20","assigneeId":"%s"}"""
                .formatted(TestUser.BOB.id()))
                .andExpect(status().isBadRequest());
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A-01: a due date in the past is allowed and shows as overdue
    @DisplayName("A-01: a due date in the past is allowed and shows as overdue")
    // A past due date is allowed (data may be entered late) and the task is immediately overdue.
    void pastDueDateIsAllowed() throws Exception {
        // Send a create-task request.
        createTask("""
                {"title":"Late entry","priority":"LOW","dueDate":"2020-01-01","assigneeId":"%s"}"""
                .formatted(TestUser.BOB.id()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.overdue").value(true));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: Creating a task while Keycloak is unreachable answers 503
    @DisplayName("Creating a task while Keycloak is unreachable answers 503")
    // If Keycloak cannot be reached to check the assignee, the answer is 503 (not a misleading 400 or 500).
    void createWithKeycloakDown() throws Exception {
        // Programs the mock: when(keycloakAdminClient.fetchAssignees())
        when(keycloakAdminClient.fetchAssignees())
                .thenThrow(new KeycloakUnavailableException("down", new IllegalStateException("timeout")));

        // Send a create-task request as Bob.
        createTask(validCreateBody(TestUser.BOB.id()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/keycloak-unavailable"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: FR-22: an assigner edits all fields and reassigns; the previous assignee loses access
    @DisplayName("FR-22: an assigner edits all fields and reassigns; the previous assignee loses access")
    // An assigner edits every field and reassigns to Carol; the status stays as it was (it is not editable here); the old assignee gets 404 afterwards.
    void updateReassigns() throws Exception {
        // Local value id: fixtures.insertTask(TestUser.BOB, TaskStatus.IN_PROGRESS).
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.IN_PROGRESS);

        // Send an update-task request.
        updateTask(id, """
                {"title":"Updated","description":"New text","priority":"LOW","dueDate":"2027-01-15",
                 "assigneeId":"%s","version":0,"status":"DONE"}""".formatted(TestUser.CAROL.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated"))
                .andExpect(jsonPath("$.description").value("New text"))
                .andExpect(jsonPath("$.priority").value("LOW"))
                .andExpect(jsonPath("$.dueDate").value("2027-01-15"))
                .andExpect(jsonPath("$.assignee.username").value("carol"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.version").value(1));

        // Calls GET "/api/tasks/{id}", id as BOB and expects is not found.
        mockMvc.perform(get("/api/tasks/{id}", id).with(TestUser.BOB.token())).andExpect(status().isNotFound());
        // Calls GET "/api/tasks/{id}", id as CAROL and expects is ok.
        mockMvc.perform(get("/api/tasks/{id}", id).with(TestUser.CAROL.token())).andExpect(status().isOk());
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-13/ADR-009: an update based on a stale version is rejected with 409 and changes nothi...
    @DisplayName("NFR-13/ADR-009: an update based on a stale version is rejected with 409 and changes nothing")
    // Two edits from the same version: the first wins, the second gets 409 and the first edit stays.
    void staleVersionIsRejected() throws Exception {
        // Local value id: fixtures.insertTask(TestUser.BOB, TaskStatus.TODO).
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);
        // Send an update-task request.
        updateTask(id, updateBody("First edit", TestUser.BOB.id(), 0)).andExpect(status().isOk());

        // Send an update-task request.
        updateTask(id, updateBody("Second edit from an old form", TestUser.BOB.id(), 0))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/concurrent-modification"));

        // Calls GET "/api/tasks/{id}", id as ALICE.
        mockMvc.perform(get("/api/tasks/{id}", id).with(TestUser.ALICE.token()))
                .andExpect(jsonPath("$.title").value("First edit"))
                .andExpect(jsonPath("$.version").value(1));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A-05: the assignee is only re-validated when it changes
    @DisplayName("A-05: the assignee is only re-validated when it changes")
    // Keeping the same assignee needs no Keycloak check (even though the directory now lists only Carol); changing to Dave is checked and refused.
    void unchangedAssigneeIsNotRevalidated() throws Exception {
        // Local value id: fixtures.insertTask(TestUser.BOB, TaskStatus.TODO).
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);
        // Programs the mock: when(keycloakAdminClient.fetchAssignees()).thenReturn(List.of(TestUse...
        when(keycloakAdminClient.fetchAssignees()).thenReturn(List.of(TestUser.CAROL.asKeycloakUser()));

        // Send an update-task request.
        updateTask(id, updateBody("Still Bob's", TestUser.BOB.id(), 0)).andExpect(status().isOk());
        // Send an update-task request.
        updateTask(id, updateBody("Now Dave's", TestUser.DAVE.id(), 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("assigneeId"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: Updating a task that does not exist answers 404
    @DisplayName("Updating a task that does not exist answers 404")
    // Updating a task that does not exist: 404.
    void updateMissingTask() throws Exception {
        // Send an update-task request.
        updateTask(999_999, updateBody("Ghost", TestUser.BOB.id(), 0)).andExpect(status().isNotFound());
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: FR-23: an assigner deletes a task; a repeated delete answers 404
    @DisplayName("FR-23: an assigner deletes a task; a repeated delete answers 404")
    // Delete answers 204; afterwards the task is gone (404), and deleting again is 404 too.
    void deleteTask() throws Exception {
        // Local value id: fixtures.insertTask(TestUser.BOB, TaskStatus.DONE).
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.DONE);

        // Calls DELETE "/api/tasks/{id}", id as ALICE.
        mockMvc.perform(delete("/api/tasks/{id}", id).with(TestUser.ALICE.token()))
                .andExpect(status().isNoContent());
        // Calls GET "/api/tasks/{id}", id as ALICE.
        mockMvc.perform(get("/api/tasks/{id}", id).with(TestUser.ALICE.token()))
                .andExpect(status().isNotFound());
        // Calls DELETE "/api/tasks/{id}", id as ALICE.
        mockMvc.perform(delete("/api/tasks/{id}", id).with(TestUser.ALICE.token()))
                .andExpect(status().isNotFound());
    }

    // Helper: POST as Alice.
    private ResultActions createTask(String json) throws Exception {
        // Calls POST "/api/tasks" as ALICE.
        return mockMvc.perform(post("/api/tasks").with(TestUser.ALICE.token())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    // Helper: PUT as Alice.
    private ResultActions updateTask(long id, String json) throws Exception {
        // Calls PUT "/api/tasks/{id}", id as ALICE.
        return mockMvc.perform(put("/api/tasks/{id}", id).with(TestUser.ALICE.token())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    // Helper: a valid create body for the given assignee.
    private static String validCreateBody(UUID assigneeId) {
        // Return a JSON/text body used by the test.
        return """
                {"title":"Prepare deck","priority":"HIGH","dueDate":"2026-12-20","assigneeId":"%s"}"""
                .formatted(assigneeId);
    }

    // Helper: an update body with a title, an assignee and the version being edited.
    private static String updateBody(String title, UUID assigneeId, long version) {
        // Return a JSON/text body used by the test.
        return """
                {"title":"%s","priority":"MEDIUM","dueDate":"2026-12-20","assigneeId":"%s","version":%d}"""
                .formatted(title, assigneeId, version);
    }
}
