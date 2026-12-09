package com.northwind.taskmanager.support;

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
@SpringBootTest(properties = "app.keycloak.assignee-cache-ttl=0s")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class AbstractIntegrationTest {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @MockitoBean
    protected KeycloakAdminClient keycloakAdminClient;

    protected TaskFixtures fixtures;

    @BeforeEach
    void resetState() {
        jdbc.execute("truncate table task, app_user restart identity cascade");
        fixtures = new TaskFixtures(jdbc);
        when(keycloakAdminClient.fetchAssignees()).thenReturn(List.of(
                TestUser.BOB.asKeycloakUser(), TestUser.CAROL.asKeycloakUser(), TestUser.DAVE.asKeycloakUser()));
    }
}
