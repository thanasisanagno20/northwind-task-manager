package com.northwind.taskmanager.task;

import com.jayway.jsonpath.JsonPath;
import com.northwind.taskmanager.support.AbstractIntegrationTest;
import com.northwind.taskmanager.support.TestUser;
import com.northwind.taskmanager.user.KeycloakUnavailableException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TaskCommandIntegrationTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("FR-20/FR-21/FR-44/SEC-06: a new task is TODO with server-set creator and time; client values ignored")
    void createSetsServerFields() throws Exception {
        Instant before = Instant.now().minusMillis(1);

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

        Instant createdAt = Instant.parse(JsonPath.read(body, "$.createdAt"));
        assertThat(createdAt).isBetween(before, Instant.now());
        mockMvc.perform(get("/api/tasks/1").with(TestUser.ALICE.token()))
                .andExpect(jsonPath("$.createdAt").value(createdAt.toString()));
    }

    @Test
    @DisplayName("FR-20: an assignee who never logged in can be assigned (mirrored from Keycloak)")
    void createForAssigneeWhoNeverLoggedIn() throws Exception {
        createTask(validCreateBody(TestUser.DAVE.id()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assignee.fullName").value("Dave Davis"));
    }

    @Test
    @DisplayName("A-05: assigning a task to yourself is rejected with a field error")
    void selfAssignmentIsRejected() throws Exception {
        createTask(validCreateBody(TestUser.ALICE.id()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/validation-error"))
                .andExpect(jsonPath("$.errors[0].field").value("assigneeId"))
                .andExpect(jsonPath("$.errors[0].message").value("cannot assign a task to yourself"));
    }

    @Test
    @DisplayName("FR-27: a user without the assignee role cannot be assigned")
    void nonAssigneeIsRejected() throws Exception {
        createTask(validCreateBody(TestUser.NOROLE.id()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("assigneeId"))
                .andExpect(jsonPath("$.errors[0].message").value("must be a user with the assignee role"));
        assertThat(jdbc.queryForObject("select count(*) from task", Integer.class)).isZero();
    }

    @Test
    @DisplayName("NFR-12: a blank title is rejected")
    void blankTitleIsRejected() throws Exception {
        createTask("""
                {"title":"   ","priority":"HIGH","dueDate":"2026-12-20","assigneeId":"%s"}"""
                .formatted(TestUser.BOB.id()))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("A-01: a due date in the past is allowed and shows as overdue")
    void pastDueDateIsAllowed() throws Exception {
        createTask("""
                {"title":"Late entry","priority":"LOW","dueDate":"2020-01-01","assigneeId":"%s"}"""
                .formatted(TestUser.BOB.id()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.overdue").value(true));
    }

    @Test
    @DisplayName("Creating a task while Keycloak is unreachable answers 503")
    void createWithKeycloakDown() throws Exception {
        when(keycloakAdminClient.fetchAssignees())
                .thenThrow(new KeycloakUnavailableException("down", new IllegalStateException("timeout")));

        createTask(validCreateBody(TestUser.BOB.id()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/keycloak-unavailable"));
    }

    @Test
    @DisplayName("FR-22: an assigner edits all fields and reassigns; the previous assignee loses access")
    void updateReassigns() throws Exception {
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.IN_PROGRESS);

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

        mockMvc.perform(get("/api/tasks/{id}", id).with(TestUser.BOB.token())).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/tasks/{id}", id).with(TestUser.CAROL.token())).andExpect(status().isOk());
    }

    @Test
    @DisplayName("NFR-13/ADR-009: an update based on a stale version is rejected with 409 and changes nothing")
    void staleVersionIsRejected() throws Exception {
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);
        updateTask(id, updateBody("First edit", TestUser.BOB.id(), 0)).andExpect(status().isOk());

        updateTask(id, updateBody("Second edit from an old form", TestUser.BOB.id(), 0))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/concurrent-modification"));

        mockMvc.perform(get("/api/tasks/{id}", id).with(TestUser.ALICE.token()))
                .andExpect(jsonPath("$.title").value("First edit"))
                .andExpect(jsonPath("$.version").value(1));
    }

    @Test
    @DisplayName("A-05: the assignee is only re-validated when it changes")
    void unchangedAssigneeIsNotRevalidated() throws Exception {
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);
        when(keycloakAdminClient.fetchAssignees()).thenReturn(List.of(TestUser.CAROL.asKeycloakUser()));

        updateTask(id, updateBody("Still Bob's", TestUser.BOB.id(), 0)).andExpect(status().isOk());
        updateTask(id, updateBody("Now Dave's", TestUser.DAVE.id(), 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("assigneeId"));
    }

    @Test
    @DisplayName("Updating a task that does not exist answers 404")
    void updateMissingTask() throws Exception {
        updateTask(999_999, updateBody("Ghost", TestUser.BOB.id(), 0)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("FR-23: an assigner deletes a task; a repeated delete answers 404")
    void deleteTask() throws Exception {
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.DONE);

        mockMvc.perform(delete("/api/tasks/{id}", id).with(TestUser.ALICE.token()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/tasks/{id}", id).with(TestUser.ALICE.token()))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/tasks/{id}", id).with(TestUser.ALICE.token()))
                .andExpect(status().isNotFound());
    }

    private ResultActions createTask(String json) throws Exception {
        return mockMvc.perform(post("/api/tasks").with(TestUser.ALICE.token())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions updateTask(long id, String json) throws Exception {
        return mockMvc.perform(put("/api/tasks/{id}", id).with(TestUser.ALICE.token())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String validCreateBody(UUID assigneeId) {
        return """
                {"title":"Prepare deck","priority":"HIGH","dueDate":"2026-12-20","assigneeId":"%s"}"""
                .formatted(assigneeId);
    }

    private static String updateBody(String title, UUID assigneeId, long version) {
        return """
                {"title":"%s","priority":"MEDIUM","dueDate":"2026-12-20","assigneeId":"%s","version":%d}"""
                .formatted(title, assigneeId, version);
    }
}
