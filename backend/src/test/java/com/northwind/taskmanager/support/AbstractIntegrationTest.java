// Package of this file: com.northwind.taskmanager.support.
package com.northwind.taskmanager.support;

// Imports: the Keycloak client we replace with a mock, Spring test tools, MockMvc (calls controllers without a real server).
import com.northwind.taskmanager.user.KeycloakAdminClient;
// JUnit: runs before every test.
import org.junit.jupiter.api.BeforeEach;
// Spring: inject a bean here.
import org.springframework.beans.factory.annotation.Autowired;
// Spring Boot test: provides MockMvc for HTTP-level tests.
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
// Spring Boot test: starts the full application context.
import org.springframework.boot.test.context.SpringBootTest;
// Spring: pull another configuration class in.
import org.springframework.context.annotation.Import;
// Spring: plain SQL helper.
import org.springframework.jdbc.core.JdbcTemplate;
// Spring test: replaces a bean with a Mockito mock.
import org.springframework.test.context.bean.override.mockito.MockitoBean;
// Spring test: calls controllers without a real server.
import org.springframework.test.web.servlet.MockMvc;

// JDK: ordered collection.
import java.util.List;

// Mockito: define a mock's answer.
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

    // Spring injects the matching bean here.
    @Autowired
    // Sends requests to the application in tests.
    protected MockMvc mockMvc;

    // Spring injects the matching bean here.
    @Autowired
    // Direct SQL access for arranging and checking database state.
    protected JdbcTemplate jdbc;

    // Replace the real Keycloak Admin client with a Mockito mock: no Keycloak is needed in tests.
    @MockitoBean
    // Field keycloakAdminClient of type KeycloakAdminClient.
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
