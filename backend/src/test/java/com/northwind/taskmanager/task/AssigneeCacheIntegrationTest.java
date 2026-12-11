package com.northwind.taskmanager.task;

import com.northwind.taskmanager.support.AbstractIntegrationTest;
import com.northwind.taskmanager.support.TestUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs with a real cache TTL, unlike the other integration tests. Kept to a single test on purpose: the cache lives
 * as long as the application context, while the base class empties the database before every test.
 */
@TestPropertySource(properties = "app.keycloak.assignee-cache-ttl=60s")
class AssigneeCacheIntegrationTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("FR-27: a failed request that filled the assignee cache does not break a later assignment")
    void cacheFilledByFailedRequestStillHasPersistedAssignees() throws Exception {
        long id = fixtures.insertTask(TestUser.BOB, TaskStatus.TODO);

        // Cold cache: this request loads the directory (Bob, Carol, Dave), then fails with 400.
        mockMvc.perform(put("/api/tasks/{id}", id).with(TestUser.ALICE.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Reassign","priority":"LOW","dueDate":"2026-12-20",
                                 "assigneeId":"%s","version":0}""".formatted(TestUser.NOROLE.id())))
                .andExpect(status().isBadRequest());

        // Warm cache: Dave has never logged in, so his app_user row must come from the earlier directory load.
        mockMvc.perform(post("/api/tasks").with(TestUser.ALICE.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"For Dave","priority":"HIGH","dueDate":"2026-12-20","assigneeId":"%s"}"""
                                .formatted(TestUser.DAVE.id())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assignee.fullName").value("Dave Davis"));

        verify(keycloakAdminClient, times(1)).fetchAssignees();
    }
}
