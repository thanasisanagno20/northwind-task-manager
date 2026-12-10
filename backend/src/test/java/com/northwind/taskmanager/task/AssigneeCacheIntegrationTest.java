// Package of this file: com.northwind.taskmanager.task.
package com.northwind.taskmanager.task;

// Imports: the shared test base, the demo users, JUnit, HTTP/MockMvc helpers and Mockito's verify().
import com.northwind.taskmanager.support.AbstractIntegrationTest;
// Our own class TestUser (package support).
import com.northwind.taskmanager.support.TestUser;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// OpenAPI or Spring: a content type such as application/json (see usage).
import org.springframework.http.MediaType;
// Spring test: settings for this test class only.
import org.springframework.test.context.TestPropertySource;

// Mockito: expected number of calls.
import static org.mockito.Mockito.times;
// Mockito: check that a call happened.
import static org.mockito.Mockito.verify;
// MockMvc: builds a POST request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
// MockMvc: builds a PUT request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
// MockMvc: assert on a JSON field.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
// MockMvc: assert on the HTTP status.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs with a real cache TTL, unlike the other integration tests. Kept to a single test on purpose: the cache lives
 * as long as the application context, while the base class empties the database before every test.
 */
// Overrides the base class setting: here the assignee list IS cached for 60 seconds.
// One test case; the name carries the requirement id (FR-27) it protects.
@TestPropertySource(properties = "app.keycloak.assignee-cache-ttl=60s")
// Extends the base class, so it gets the database, MockMvc and the mocked Keycloak client.
class AssigneeCacheIntegrationTest extends AbstractIntegrationTest {

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: FR-27: a failed request that filled the assignee cache does not break a later assignment
    @DisplayName("FR-27: a failed request that filled the assignee cache does not break a later assignment")
    // Test: cache filled by failed request still has persisted assignees.
    void cacheFilledByFailedRequestStillHasPersistedAssignees() throws Exception {
        // Arrange: a task for Bob exists in the database.
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);

        // Cold cache: this request loads the directory (Bob, Carol, Dave), then fails with 400.
        // Act 1: Alice (assigner) tries to reassign the task to a user with no assignee role. The server loads the assignee
        // list (filling the cache) and then rejects the request with 400.
        mockMvc.perform(put("/api/tasks/{id}", id).with(TestUser.ALICE.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        // The JSON request body written as a Java text block; %s is replaced by the id below.
                        .content("""
                                {"title":"Reassign","priority":"LOW","dueDate":"2026-12-20",
                                 "assigneeId":"%s","version":0}""".formatted(TestUser.NOROLE.id())))
                // Expect HTTP 400.
                .andExpect(status().isBadRequest());

        // Warm cache: Dave has never logged in, so his app_user row must come from the earlier directory load.
        // Act 2: now create a task for Dave, who has never logged in. His database row must exist even though the cache
        // is warm, because the first (failed) request already saved the directory's people.
        mockMvc.perform(post("/api/tasks").with(TestUser.ALICE.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"For Dave","priority":"HIGH","dueDate":"2026-12-20","assigneeId":"%s"}"""
                                .formatted(TestUser.DAVE.id())))
                // Expect HTTP 201 and the assignee's full name in the JSON response.
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assignee.fullName").value("Dave Davis"));

        // Keycloak was asked exactly once in total: the second request used the cache.
        verify(keycloakAdminClient, times(1)).fetchAssignees();
    }
}
