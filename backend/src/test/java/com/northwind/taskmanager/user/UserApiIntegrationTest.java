package com.northwind.taskmanager.user;

// Imports: test base and demo users, JDBC/time types, Mockito and MockMvc helpers.
import com.northwind.taskmanager.support.AbstractIntegrationTest;
// Our own class TestUser (package support).
import com.northwind.taskmanager.support.TestUser;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// Spring: inject a bean here.
import org.springframework.beans.factory.annotation.Autowired;
// OpenAPI or Spring: a content type such as application/json (see usage).
import org.springframework.http.MediaType;

// JDK: SQL timestamp type.
import java.sql.Timestamp;
// JDK: an amount of time.
import java.time.Duration;
// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: units of time (days, seconds ...).
import java.time.temporal.ChronoUnit;
// JDK: ordered collection.
import java.util.List;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;
// Mockito: check that nothing was called.
import static org.mockito.Mockito.verifyNoInteractions;
// Mockito: define a mock's answer.
import static org.mockito.Mockito.when;
// MockMvc: builds a GET request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
// Spring test: check or set the request or response body.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
// MockMvc: assert on a JSON field.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
// MockMvc: assert on the HTTP status.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// End-to-end tests of /api/me and /api/users/assignees.
class UserApiIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    // Direct access to the user table to verify what the API stored.
    private AppUserRepository userRepository;

    @Test
    @DisplayName("FR-03/A-06: GET /api/me returns the caller and mirrors them into app_user")
    // /api/me returns who the caller is and saves/refreshes their row in the user table.
    void meReturnsAndRecordsCaller() throws Exception {
        mockMvc.perform(get("/api/me").with(TestUser.ALICE.token()))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"id":"a11ce000-0000-4000-8000-000000000001","username":"alice",
                         "fullName":"Alice Anderson","role":"ASSIGNER"}""", true));

        AppUser stored = userRepository.findById(TestUser.ALICE.id()).orElseThrow();
        assertThat(stored.getFullName()).isEqualTo("Alice Anderson");
        assertThat(stored.getLastSeenAt()).isNotNull();
    }

    @Test
    @DisplayName("A-06: an unchanged, recently seen caller is not written again")
    // A caller seen a minute ago with the same name is not written again (saves database writes).
    void unchangedCallerIsNotRewritten() throws Exception {
        Instant recentlySeen = Instant.now().minus(Duration.ofMinutes(1)).truncatedTo(ChronoUnit.MILLIS);
        insertAlice("Alice Anderson", recentlySeen);

        mockMvc.perform(get("/api/me").with(TestUser.ALICE.token())).andExpect(status().isOk());

        assertThat(userRepository.findById(TestUser.ALICE.id()).orElseThrow().getLastSeenAt())
                .isEqualTo(recentlySeen);
    }

    @Test
    @DisplayName("A-06: a name changed in Keycloak, or an old last-seen time, is written")
    // A changed name, or a last-seen time that is an hour old, triggers a write.
    void changedOrStaleCallerIsRewritten() throws Exception {
        Instant longAgo = Instant.now().minus(Duration.ofHours(1));
        insertAlice("Alice Old-Name", Instant.now());

        mockMvc.perform(get("/api/me").with(TestUser.ALICE.token())).andExpect(status().isOk());
        assertThat(userRepository.findById(TestUser.ALICE.id()).orElseThrow().getFullName())
                .isEqualTo("Alice Anderson");

        jdbc.update("update app_user set last_seen_at = ? where id = ?", Timestamp.from(longAgo), TestUser.ALICE.id());
        mockMvc.perform(get("/api/me").with(TestUser.ALICE.token())).andExpect(status().isOk());
        assertThat(userRepository.findById(TestUser.ALICE.id()).orElseThrow().getLastSeenAt()).isAfter(longAgo);
    }

    @Test
    @DisplayName("A-06: a username reused by a new Keycloak account does not break the upsert")
    // Usernames are unique in the table: if a new account reuses a username, the old row gets a placeholder username instead of making the upsert fail.
    void reusedUsernameIsReleasedFromStaleRow() throws Exception {
        UUID staleId = UUID.fromString("01d00000-0000-4000-8000-000000000099");
        jdbc.update("insert into app_user (id, username, full_name) values (?, 'bob', 'Old Bob')", staleId);

        mockMvc.perform(get("/api/me").with(TestUser.BOB.token())).andExpect(status().isOk());

        assertThat(userRepository.findById(TestUser.BOB.id()).orElseThrow().getUsername()).isEqualTo("bob");
        assertThat(userRepository.findById(staleId).orElseThrow().getUsername()).isEqualTo(staleId.toString());
    }

    @Test
    @DisplayName("A-07: a user without an application role is not mirrored")
    // Someone without an application role is refused (403) and not stored at all.
    void userWithoutRoleIsNotRecorded() throws Exception {
        mockMvc.perform(get("/api/me").with(TestUser.NOROLE.token())).andExpect(status().isForbidden());

        assertThat(userRepository.count()).isZero();
    }

    @Test
    @DisplayName("FR-27/A-05: assignees are sorted by full name and exclude the caller")
    // Keycloak returns Dave, Alice (the caller) and Bob; the API answers sorted, without the caller.
    void assigneesSortedWithoutCaller() throws Exception {
        when(keycloakAdminClient.fetchAssignees()).thenReturn(List.of(
                TestUser.DAVE.asKeycloakUser(), TestUser.ALICE.asKeycloakUser(), TestUser.BOB.asKeycloakUser()));

        mockMvc.perform(get("/api/users/assignees").with(TestUser.ALICE.token()))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id":"b0b00000-0000-4000-8000-000000000002","username":"bob","fullName":"Bob Brown"},
                         {"id":"da7e0000-0000-4000-8000-000000000004","username":"dave","fullName":"Dave Davis"}]""",
                        true));
    }

    @Test
    @DisplayName("ADR-007: listed assignees are mirrored even if they never logged in")
    // People from the directory are saved even if they never logged in (lastSeenAt stays null).
    void listedAssigneesAreRecorded() throws Exception {
        mockMvc.perform(get("/api/users/assignees").with(TestUser.ALICE.token())).andExpect(status().isOk());

        AppUser carol = userRepository.findById(TestUser.CAROL.id()).orElseThrow();
        assertThat(carol.getFullName()).isEqualTo("Carol Clark");
        assertThat(carol.getLastSeenAt()).isNull();
    }

    @Test
    @DisplayName("SEC-04: an assignee cannot list assignees and Keycloak is not even asked")
    // An assignee gets 403 and Keycloak is never contacted.
    void assigneeCannotListAssignees() throws Exception {
        mockMvc.perform(get("/api/users/assignees").with(TestUser.BOB.token()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(keycloakAdminClient);
    }

    @Test
    @DisplayName("Keycloak unreachable with a cold cache answers 503 keycloak-unavailable")
    // Keycloak is unreachable: the API answers 503 with a problem body of type keycloak-unavailable.
    void keycloakOutageIsServiceUnavailable() throws Exception {
        when(keycloakAdminClient.fetchAssignees())
                .thenThrow(new KeycloakUnavailableException("down", new IllegalStateException("connection refused")));

        mockMvc.perform(get("/api/users/assignees").with(TestUser.ALICE.token()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/keycloak-unavailable"))
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.instance").value("/api/users/assignees"));
    }

    // Helper: pre-insert Alice's row with a given name and last-seen time.
    private void insertAlice(String fullName, Instant lastSeenAt) {
        jdbc.update("insert into app_user (id, username, full_name, last_seen_at) values (?, 'alice', ?, ?)",
                TestUser.ALICE.id(), fullName, Timestamp.from(lastSeenAt));
    }
}
