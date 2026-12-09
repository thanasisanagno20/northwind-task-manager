package com.northwind.taskmanager.support;

// Imports: the Keycloak client we replace with a mock, Spring test tools, MockMvc (calls controllers without a real server).
import com.northwind.taskmanager.user.KeycloakAdminClient;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;

/**
 * Base class for L2 tests. All subclasses share one configuration, so Spring caches a single application context
 * (and a single PostgreSQL container) for the whole suite.
 *
 * <p>Keycloak is replaced by a mock that knows the shipped realm's assignees. The assignee cache TTL is zero so each
 * test sees exactly what it stubbed, never a list cached by an earlier test.
 */
// Start the full application for the test. The assignee cache lifetime is 0 so cached lists cannot leak between tests.
@SpringBootTest(properties = "app.keycloak.assignee-cache-ttl=0s")
// Provide a MockMvc: it sends fake HTTP requests through the real filters and controllers.
@AutoConfigureMockMvc
// Use the real PostgreSQL container defined in TestcontainersConfiguration.
@Import(TestcontainersConfiguration.class)
// abstract: only subclasses are tests. Every subclass shares this setup, so Spring starts ONE application.
public abstract class AbstractIntegrationTest {

    @Autowired
    // Sends requests to the application in tests.
    protected MockMvc mockMvc;

    @Autowired
    // Direct SQL access for arranging and checking database state.
    protected JdbcTemplate jdbc;

    // Replace the real Keycloak Admin client with a Mockito mock: no Keycloak is needed in tests.
    @MockitoBean
    protected KeycloakAdminClient keycloakAdminClient;

    // Helper that inserts tasks directly into the database.
    protected TaskFixtures fixtures;

    // Runs before every test method so each test starts from a clean, known state.
    @BeforeEach
    void resetState() {
        // Empty the tables and restart the id counters; cascade also clears tables that reference them.
        jdbc.execute("truncate table task, app_user restart identity cascade");
        // A fresh fixtures helper bound to this JDBC connection.
        fixtures = new TaskFixtures(jdbc);
        // Default Keycloak answer: the three assignees of the demo realm (tests may override it).
        when(keycloakAdminClient.fetchAssignees()).thenReturn(List.of(
                TestUser.BOB.asKeycloakUser(), TestUser.CAROL.asKeycloakUser(), TestUser.DAVE.asKeycloakUser()));
    }
}
