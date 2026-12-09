package com.northwind.taskmanager.user;

import com.northwind.taskmanager.security.Caller;
import com.northwind.taskmanager.security.Role;
import com.northwind.taskmanager.support.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AssigneeDirectoryTest {

    private static final KeycloakUser DAVE = user("da7e0000-0000-4000-8000-000000000004", "dave", "Dave Davis");
    private static final KeycloakUser BOB = user("b0b00000-0000-4000-8000-000000000002", "bob", "Bob Brown");
    private static final KeycloakUser CAROL = user("ca201000-0000-4000-8000-000000000003", "carol", "carol Clark");
    private static final Duration TTL = Duration.ofSeconds(60);

    private final KeycloakAdminClient keycloak = mock(KeycloakAdminClient.class);
    private final UserService userService = mock(UserService.class);
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-09T10:00:00Z"));
    private AssigneeDirectory directory;

    @BeforeEach
    void setUp() {
        KeycloakAdminProperties properties = new KeycloakAdminProperties(
                "http://keycloak.test", "northwind", "task-manager-backend", "secret", TTL);
        directory = new AssigneeDirectory(keycloak, userService, clock, properties);
    }

    @Test
    @DisplayName("FR-27: assignees are sorted by full name, case-insensitively")
    void sortsByFullName() {
        when(keycloak.fetchAssignees()).thenReturn(List.of(DAVE, CAROL, BOB));

        assertThat(directory.assigneesFor(assigner()))
                .extracting(UserRef::username).containsExactly("bob", "carol", "dave");
    }

    @Test
    @DisplayName("A-05: the caller is never offered as an assignee")
    void excludesCaller() {
        when(keycloak.fetchAssignees()).thenReturn(List.of(DAVE, CAROL, BOB));
        Caller bobAsAssigner = new Caller(BOB.id(), "bob", "Bob Brown", Role.ASSIGNER);

        assertThat(directory.assigneesFor(bobAsAssigner))
                .extracting(UserRef::username).containsExactly("carol", "dave");
    }

    @Test
    @DisplayName("ADR-007: directory users are mirrored into app_user when fetched")
    void recordsFetchedUsers() {
        when(keycloak.fetchAssignees()).thenReturn(List.of(BOB));

        directory.assigneesFor(assigner());

        verify(userService).recordDirectoryUsers(List.of(BOB));
    }

    @Test
    @DisplayName("ADR-018: the list is reused within the TTL and fetched again after it")
    void cachesForTtl() {
        when(keycloak.fetchAssignees()).thenReturn(List.of(BOB));

        directory.assigneesFor(assigner());
        clock.advance(TTL.minusSeconds(1));
        directory.assigneesFor(assigner());
        verify(keycloak, times(1)).fetchAssignees();

        clock.advance(Duration.ofSeconds(1));
        directory.assigneesFor(assigner());
        verify(keycloak, times(2)).fetchAssignees();
    }

    @Test
    @DisplayName("Keycloak outage with a cold cache propagates as unavailable (503)")
    void coldCacheOutagePropagates() {
        when(keycloak.fetchAssignees()).thenThrow(new KeycloakUnavailableException("down", new RuntimeException()));

        assertThatThrownBy(() -> directory.assigneesFor(assigner()))
                .isInstanceOf(KeycloakUnavailableException.class);
    }

    private static Caller assigner() {
        return new Caller(UUID.fromString("a11ce000-0000-4000-8000-000000000001"), "alice", "Alice Anderson",
                Role.ASSIGNER);
    }

    private static KeycloakUser user(String id, String username, String fullName) {
        return new KeycloakUser(UUID.fromString(id), username, fullName);
    }
}
