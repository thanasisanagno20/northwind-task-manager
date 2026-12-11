// Package of this file: com.northwind.taskmanager.common.error.
package com.northwind.taskmanager.common.error;

// Imports: test base, demo users, MockMvc and Hamcrest helpers.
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

// Hamcrest: contains these items in any order.
import static org.hamcrest.Matchers.containsInAnyOrder;
// Hamcrest: collection is empty.
import static org.hamcrest.Matchers.empty;
// MockMvc: builds a DELETE request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
// MockMvc: builds a GET request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
// MockMvc: builds a PATCH request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
// MockMvc: builds a POST request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
// Spring test: check or set the request or response body.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
// MockMvc: assert on a JSON field.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
// MockMvc: assert on the HTTP status.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The RFC 9457 body shape for every error status the API produces (NFR-11, ADR-008). */
// Checks that every kind of error answers with the same documented shape (RFC 9457 "problem details").
class ProblemDetailIntegrationTest extends AbstractIntegrationTest {

    // Prefix of our problem type URIs.
    private static final String PROBLEMS = "https://northwind.example/problems/";

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-11/NFR-12: bean validation errors list every invalid field
    @DisplayName("NFR-11/NFR-12: bean validation errors list every invalid field")
    // A bad create request: 400 with a list of every invalid field (title blank, priority missing) and no stack trace.
    void beanValidationListsFields() throws Exception {
        // Send a create-task request.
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

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-11: malformed JSON is a validation error without field entries
    @DisplayName("NFR-11: malformed JSON is a validation error without field entries")
    // Broken JSON: 400 with a plain message and no field list.
    void malformedJson() throws Exception {
        // Send a create-task request.
        postTask("{\"title\": ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value(PROBLEMS + "validation-error"))
                .andExpect(jsonPath("$.detail").value("The request body is not valid JSON."))
                .andExpect(jsonPath("$.errors", empty()));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-12: an unknown enum value in the body names the field and the allowed values
    @DisplayName("NFR-12: an unknown enum value in the body names the field and the allowed values")
    // An unknown priority value names the field and lists the allowed values.
    void badEnumInBody() throws Exception {
        // Send a create-task request as Bob.
        postTask(body("\"URGENT\"", "\"2026-12-20\"", "\"" + TestUser.BOB.id() + "\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("priority"))
                .andExpect(jsonPath("$.errors[0].message").value("must be one of [LOW, MEDIUM, HIGH]"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-12: an invalid UUID in the body names the field
    @DisplayName("NFR-12: an invalid UUID in the body names the field")
    // A bad UUID in the body names the field.
    void badUuidInBody() throws Exception {
        // Send a create-task request.
        postTask(body("\"HIGH\"", "\"2026-12-20\"", "\"not-a-uuid\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("assigneeId"))
                .andExpect(jsonPath("$.errors[0].message").value("must be a valid UUID"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-12: an invalid date in the body names the field
    @DisplayName("NFR-12: an invalid date in the body names the field")
    // A bad date names the field and the expected format.
    void badDateInBody() throws Exception {
        // Send a create-task request as Bob.
        postTask(body("\"HIGH\"", "\"2026-13-45\"", "\"" + TestUser.BOB.id() + "\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("dueDate"))
                .andExpect(jsonPath("$.errors[0].message").value("must be a date in the format YYYY-MM-DD"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-12: invalid enum and UUID query parameters name the parameter
    @DisplayName("NFR-12: invalid enum and UUID query parameters name the parameter")
    // Bad query parameters (status=SOON, assigneeId=bob) are reported by parameter name.
    void badQueryParameters() throws Exception {
        // Calls GET "/api/tasks" as ALICE.
        mockMvc.perform(get("/api/tasks").param("status", "SOON").with(TestUser.ALICE.token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value(PROBLEMS + "validation-error"))
                .andExpect(jsonPath("$.errors[0].field").value("status"))
                .andExpect(jsonPath("$.errors[0].message").value("must be one of [TODO, IN_PROGRESS, BLOCKED, DONE]"));
        // Calls GET "/api/tasks" as ALICE.
        mockMvc.perform(get("/api/tasks").param("assigneeId", "bob").with(TestUser.ALICE.token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("assigneeId"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-12: a non-numeric task id names the path variable
    @DisplayName("NFR-12: a non-numeric task id names the path variable")
    // /api/tasks/abc: the path variable "id" must be a number.
    void badPathVariable() throws Exception {
        // Calls GET "/api/tasks/abc" as ALICE.
        mockMvc.perform(get("/api/tasks/abc").with(TestUser.ALICE.token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("id"))
                .andExpect(jsonPath("$.errors[0].message").value("must be a number"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-11: 401 problem shape
    @DisplayName("NFR-11: 401 problem shape")
    // 401 body: type, title, status, detail, and the request path as instance.
    void unauthenticatedShape() throws Exception {
        // Calls GET "/api/me".
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value(PROBLEMS + "unauthenticated"))
                .andExpect(jsonPath("$.title").value("Unauthenticated"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").exists())
                .andExpect(jsonPath("$.instance").value("/api/me"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-11: 403 problem shape
    @DisplayName("NFR-11: 403 problem shape")
    // 403 body: Bob (assignee) trying to delete a task.
    void forbiddenShape() throws Exception {
        // Calls DELETE "/api/tasks/1" as BOB.
        mockMvc.perform(delete("/api/tasks/1").with(TestUser.BOB.token()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(PROBLEMS + "forbidden"))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.instance").value("/api/tasks/1"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-11: 404 problem shape, also for an unknown API path
    @DisplayName("NFR-11: 404 problem shape, also for an unknown API path")
    // 404 body for a missing task, and also for a path that does not exist at all.
    void notFoundShape() throws Exception {
        // Calls GET "/api/tasks/42" as ALICE.
        mockMvc.perform(get("/api/tasks/42").with(TestUser.ALICE.token()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(PROBLEMS + "not-found"))
                .andExpect(jsonPath("$.title").value("Not found"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Task 42 was not found."))
                .andExpect(jsonPath("$.instance").value("/api/tasks/42"));
        // Calls GET "/api/nothing-here" as ALICE.
        mockMvc.perform(get("/api/nothing-here").with(TestUser.ALICE.token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value(PROBLEMS + "not-found"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-11: 409 problem shape
    @DisplayName("NFR-11: 409 problem shape")
    // 409 body: moving a DONE task back to TODO as an assignee is an invalid status transition.
    void conflictShape() throws Exception {
        // Local value id: fixtures.insertTask(TestUser.BOB, TaskStatus.DONE).
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.DONE);

        // Calls PATCH "/api/tasks/{id}/status", id as BOB.
        mockMvc.perform(patch("/api/tasks/{id}/status", id).with(TestUser.BOB.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"TODO\",\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(PROBLEMS + "invalid-status-transition"))
                .andExpect(jsonPath("$.title").value("Invalid status transition"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.instance").value("/api/tasks/" + id + "/status"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-11: framework errors 405 and 415 carry our problem types
    @DisplayName("NFR-11: framework errors 405 and 415 carry our problem types")
    // Errors raised by Spring itself (405 wrong method, 415 wrong content type) also use our problem types.
    void frameworkErrorsAreTyped() throws Exception {
        // Calls DELETE "/api/tasks" as ALICE.
        mockMvc.perform(delete("/api/tasks").with(TestUser.ALICE.token()))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.type").value(PROBLEMS + "method-not-allowed"));
        // Calls POST "/api/tasks" as ALICE.
        mockMvc.perform(post("/api/tasks").with(TestUser.ALICE.token())
                        .contentType(MediaType.TEXT_PLAIN).content("title"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.type").value(PROBLEMS + "unsupported-media-type"));
    }

    // Helper: POST a task as Alice with the given raw JSON.
    private ResultActions postTask(String json) throws Exception {
        // Calls POST "/api/tasks" as ALICE.
        return mockMvc.perform(post("/api/tasks").with(TestUser.ALICE.token())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    // Helper: build a JSON task body from raw JSON values (so tests can pass invalid ones).
    private static String body(String priority, String dueDate, String assigneeId) {
        // Return a JSON/text body used by the test.
        return "{\"title\":\"Task\",\"priority\":%s,\"dueDate\":%s,\"assigneeId\":%s}"
                .formatted(priority, dueDate, assigneeId);
    }
}
