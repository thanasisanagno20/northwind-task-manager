// Package of this file: com.northwind.taskmanager.security.
package com.northwind.taskmanager.security;

// Imports: test base, demo users and MockMvc/Hamcrest helpers.
import com.northwind.taskmanager.support.AbstractIntegrationTest;
// Our own class TestUser (package support).
import com.northwind.taskmanager.support.TestUser;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// OpenAPI or Spring: a content type such as application/json (see usage).
import org.springframework.http.MediaType;

// Hamcrest: text starts with a prefix.
import static org.hamcrest.Matchers.startsWith;
// MockMvc: builds a GET request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
// MockMvc: builds a POST request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
// Spring test: check or set the request or response body.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
// Spring test: check or set a header.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
// MockMvc: assert on a JSON field.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
// MockMvc: assert on the HTTP status.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// End-to-end checks of the security filter chain: who gets 401, who gets 403, what is public.
class SecurityRulesIntegrationTest extends AbstractIntegrationTest {

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: SEC-02: request without a token gets 401 problem+json and a Bearer challenge
    @DisplayName("SEC-02: request without a token gets 401 problem+json and a Bearer challenge")
    // No token: 401 with a Bearer challenge and a machine-readable problem body naming the path.
    void missingTokenIsUnauthenticated() throws Exception {
        // Calls GET "/api/tasks".
        mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", startsWith("Bearer")))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/unauthenticated"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.instance").value("/api/tasks"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: SEC-02: malformed bearer token gets 401 with error=invalid_token
    @DisplayName("SEC-02: malformed bearer token gets 401 with error=invalid_token")
    // A token that is not a valid JWT: 401 with error=invalid_token.
    void malformedTokenIsUnauthenticated() throws Exception {
        // Calls GET "/api/tasks".
        mockMvc.perform(get("/api/tasks").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", startsWith("Bearer error=\"invalid_token\"")))
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/unauthenticated"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A-07: authenticated user without an application role gets 403 problem+json
    @DisplayName("A-07: authenticated user without an application role gets 403 problem+json")
    // A valid user without an application role is authenticated but not allowed: 403.
    void userWithoutRoleIsForbidden() throws Exception {
        // Calls GET "/api/tasks" as NOROLE.
        mockMvc.perform(get("/api/tasks").with(TestUser.NOROLE.token()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/forbidden"))
                .andExpect(jsonPath("$.status").value(403));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: SEC-04: assignee is rejected by the filter chain before the request body is read
    @DisplayName("SEC-04: assignee is rejected by the filter chain before the request body is read")
    // An assignee posting broken JSON still gets 403, not 400: the role check happens before the body is read.
    void assigneeCannotReachAssignerEndpointEvenWithGarbageBody() throws Exception {
        // Calls POST "/api/tasks" as BOB.
        mockMvc.perform(post("/api/tasks").with(TestUser.BOB.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/forbidden"));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: Paths outside /api and the health endpoint are denied even with a valid role
    @DisplayName("Paths outside /api and the health endpoint are denied even with a valid role")
    // Anything outside /api (like /actuator/env) is denied by default.
    void unknownPathsAreDenied() throws Exception {
        // Calls GET "/actuator/env" as ALICE.
        mockMvc.perform(get("/actuator/env").with(TestUser.ALICE.token()))
                .andExpect(status().isForbidden());
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: Health endpoint is public and reveals no details
    @DisplayName("Health endpoint is public and reveals no details")
    // The health endpoint answers without a token and only says UP (no internals leaked); docker uses it for health checks.
    void healthIsPublicWithoutDetails() throws Exception {
        // Calls GET "/actuator/health".
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"UP\"}", true));
    }
}
