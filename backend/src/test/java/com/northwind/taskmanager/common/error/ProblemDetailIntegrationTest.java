package com.northwind.taskmanager.common.error;

import com.northwind.taskmanager.support.AbstractIntegrationTest;
import com.northwind.taskmanager.support.TestUser;
import com.northwind.taskmanager.task.TaskStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The RFC 9457 body shape for every error status the API produces (NFR-11, ADR-008). */
class ProblemDetailIntegrationTest extends AbstractIntegrationTest {

    private static final String PROBLEMS = "https://northwind.example/problems/";

    @Test
    @DisplayName("NFR-11/NFR-12: bean validation errors list every invalid field")
    void beanValidationListsFields() throws Exception {
        postTask("{\"title\":\"  \",\"dueDate\":\"2026-12-20\",\"assigneeId\":\"%s\"}"
                .formatted(TestUser.BOB.id()))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(PROBLEMS + "validation-error"))
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("The request contains invalid fields."))
                .andExpect(jsonPath("$.instance").value("/api/tasks"))
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("title", "priority")))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    @DisplayName("NFR-11: malformed JSON is a validation error without field entries")
    void malformedJson() throws Exception {
        postTask("{\"title\": ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value(PROBLEMS + "validation-error"))
                .andExpect(jsonPath("$.detail").value("The request body is not valid JSON."))
                .andExpect(jsonPath("$.errors", empty()));
    }

    @Test
    @DisplayName("NFR-12: an unknown enum value in the body names the field and the allowed values")
    void badEnumInBody() throws Exception {
        postTask(body("\"URGENT\"", "\"2026-12-20\"", "\"" + TestUser.BOB.id() + "\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("priority"))
                .andExpect(jsonPath("$.errors[0].message").value("must be one of [LOW, MEDIUM, HIGH]"));
    }

    @Test
    @DisplayName("NFR-12: an invalid UUID in the body names the field")
    void badUuidInBody() throws Exception {
        postTask(body("\"HIGH\"", "\"2026-12-20\"", "\"not-a-uuid\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("assigneeId"))
                .andExpect(jsonPath("$.errors[0].message").value("must be a valid UUID"));
    }

    @Test
    @DisplayName("NFR-12: an invalid date in the body names the field")
    void badDateInBody() throws Exception {
        postTask(body("\"HIGH\"", "\"2026-13-45\"", "\"" + TestUser.BOB.id() + "\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("dueDate"))
                .andExpect(jsonPath("$.errors[0].message").value("must be a date in the format YYYY-MM-DD"));
    }

    @Test
    @DisplayName("NFR-12: invalid enum and UUID query parameters name the parameter")
    void badQueryParameters() throws Exception {
        mockMvc.perform(get("/api/tasks").param("status", "SOON").with(TestUser.ALICE.token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value(PROBLEMS + "validation-error"))
                .andExpect(jsonPath("$.errors[0].field").value("status"))
                .andExpect(jsonPath("$.errors[0].message").value("must be one of [TODO, IN_PROGRESS, BLOCKED, DONE]"));
        mockMvc.perform(get("/api/tasks").param("assigneeId", "bob").with(TestUser.ALICE.token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("assigneeId"));
    }

    @Test
    @DisplayName("NFR-12: a non-numeric task id names the path variable")
    void badPathVariable() throws Exception {
        mockMvc.perform(get("/api/tasks/abc").with(TestUser.ALICE.token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("id"))
                .andExpect(jsonPath("$.errors[0].message").value("must be a number"));
    }

    @Test
    @DisplayName("NFR-11: 401 problem shape")
    void unauthenticatedShape() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value(PROBLEMS + "unauthenticated"))
                .andExpect(jsonPath("$.title").value("Unauthenticated"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").exists())
                .andExpect(jsonPath("$.instance").value("/api/me"));
    }

    @Test
    @DisplayName("NFR-11: 403 problem shape")
    void forbiddenShape() throws Exception {
        mockMvc.perform(delete("/api/tasks/1").with(TestUser.BOB.token()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(PROBLEMS + "forbidden"))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.instance").value("/api/tasks/1"));
    }

    @Test
    @DisplayName("NFR-11: 404 problem shape, also for an unknown API path")
    void notFoundShape() throws Exception {
        mockMvc.perform(get("/api/tasks/42").with(TestUser.ALICE.token()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(PROBLEMS + "not-found"))
                .andExpect(jsonPath("$.title").value("Not found"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Task 42 was not found."))
                .andExpect(jsonPath("$.instance").value("/api/tasks/42"));
        mockMvc.perform(get("/api/nothing-here").with(TestUser.ALICE.token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value(PROBLEMS + "not-found"));
    }

    @Test
    @DisplayName("NFR-11: 409 problem shape")
    void conflictShape() throws Exception {
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.DONE);

        mockMvc.perform(patch("/api/tasks/{id}/status", id).with(TestUser.BOB.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"TODO\",\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(PROBLEMS + "invalid-status-transition"))
                .andExpect(jsonPath("$.title").value("Invalid status transition"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.instance").value("/api/tasks/" + id + "/status"));
    }

    @Test
    @DisplayName("NFR-11: framework errors 405 and 415 carry our problem types")
    void frameworkErrorsAreTyped() throws Exception {
        mockMvc.perform(delete("/api/tasks").with(TestUser.ALICE.token()))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.type").value(PROBLEMS + "method-not-allowed"));
        mockMvc.perform(post("/api/tasks").with(TestUser.ALICE.token())
                        .contentType(MediaType.TEXT_PLAIN).content("title"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.type").value(PROBLEMS + "unsupported-media-type"));
    }

    private ResultActions postTask(String json) throws Exception {
        return mockMvc.perform(post("/api/tasks").with(TestUser.ALICE.token())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String body(String priority, String dueDate, String assigneeId) {
        return "{\"title\":\"Task\",\"priority\":%s,\"dueDate\":%s,\"assigneeId\":%s}"
                .formatted(priority, dueDate, assigneeId);
    }
}
