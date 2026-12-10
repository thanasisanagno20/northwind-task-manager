// Package of this file: com.northwind.taskmanager.user.
package com.northwind.taskmanager.user;

// Imports: the classes under test and their collaborators, the fake clock, JUnit, AssertJ and Mockito.
import com.northwind.taskmanager.common.error.InvalidFieldException;
// Our own class Caller (package security).
import com.northwind.taskmanager.security.Caller;
// Our own class Role (package security).
import com.northwind.taskmanager.security.Role;
// Our own class MutableClock (package support).
import com.northwind.taskmanager.support.MutableClock;
// JUnit: runs before every test.
import org.junit.jupiter.api.BeforeEach;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;

// JDK: an amount of time.
import java.time.Duration;
// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: ordered collection.
import java.util.List;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;
// AssertJ: asserts that code does (not) throw.
import static org.assertj.core.api.Assertions.assertThatCode;
// AssertJ: asserts the thrown exception.
import static org.assertj.core.api.Assertions.assertThatThrownBy;
// Mockito: create a fake object.
import static org.mockito.Mockito.mock;
// Mockito: expected number of calls.
import static org.mockito.Mockito.times;
// Mockito: check that a call happened.
import static org.mockito.Mockito.verify;
// Mockito: define a mock's answer.
import static org.mockito.Mockito.when;

// Unit tests of AssigneeDirectory (the cached list of assignable people). Keycloak and the user service are mocks.
class AssigneeDirectoryTest {

    // Three directory users. Carol's name starts in lower case on purpose, to test case-insensitive sorting.
    private static final KeycloakUser DAVE = user("da7e0000-0000-4000-8000-000000000004", "dave", "Dave Davis");
    // Constant BOB = user("b0b00000-0000-4000-8000-000000000002", "bob....
    private static final KeycloakUser BOB = user("b0b00000-0000-4000-8000-000000000002", "bob", "Bob Brown");
    // Constant CAROL = user("ca201000-0000-4000-8000-000000000003", "car....
    private static final KeycloakUser CAROL = user("ca201000-0000-4000-8000-000000000003", "carol", "carol Clark");
    // The cache lifetime used by these tests.
    private static final Duration TTL = Duration.ofSeconds(60);

    // Mocks and a fake clock the tests control.
    private final KeycloakAdminClient keycloak = mock(KeycloakAdminClient.class);
    // Constant userService = mock(UserService.class).
    private final UserService userService = mock(UserService.class);
    // Constant clock = new MutableClock(Instant.parse("2026-12-09T10:00:....
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-09T10:00:00Z"));
    // The class under test, rebuilt before each test.
    private AssigneeDirectory directory;

    // Build a fresh directory with a 60-second cache for every test.
    @BeforeEach
    void setUp() {
        // Settings for the client under test.
        KeycloakAdminProperties properties = new KeycloakAdminProperties(
                "http://keycloak.test", "northwind", "task-manager-backend", "secret", TTL, 100, 1000);
        // Create the object under test with the fake collaborators.
        directory = new AssigneeDirectory(keycloak, userService, clock, properties);
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: FR-27: assignees are sorted by full name, case-insensitively
    @DisplayName("FR-27: assignees are sorted by full name, case-insensitively")
    // The returned list is sorted alphabetically by full name, ignoring case.
    void sortsByFullName() {
        // Programs the mock: when(keycloak.fetchAssignees()).thenReturn(List.of(DAVE, CAROL, BOB))
        when(keycloak.fetchAssignees()).thenReturn(List.of(DAVE, CAROL, BOB));

        // Assertion: assertThat(directory.assigneesFor(assigner()))
        assertThat(directory.assigneesFor(assigner()))
                .extracting(UserRef::username).containsExactly("bob", "carol", "dave");
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A-05: the caller is never offered as an assignee
    @DisplayName("A-05: the caller is never offered as an assignee")
    // A caller never sees themselves in the list (nobody can assign a task to themselves).
    void excludesCaller() {
        // Programs the mock: when(keycloak.fetchAssignees()).thenReturn(List.of(DAVE, CAROL, BOB))
        when(keycloak.fetchAssignees()).thenReturn(List.of(DAVE, CAROL, BOB));
        // Local value bobAsAssigner: new Caller(BOB.id(), "bob", "Bob Brown", Role.ASSIGNER).
        Caller bobAsAssigner = new Caller(BOB.id(), "bob", "Bob Brown", Role.ASSIGNER);

        // Assertion: assertThat(directory.assigneesFor(bobAsAssigner))
        assertThat(directory.assigneesFor(bobAsAssigner))
                .extracting(UserRef::username).containsExactly("carol", "dave");
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: ADR-007: directory users are mirrored into app_user when fetched
    @DisplayName("ADR-007: directory users are mirrored into app_user when fetched")
    // Every fetched person is also saved to the local user table, so tasks can reference them.
    void recordsFetchedUsers() {
        // Programs the mock: when(keycloak.fetchAssignees()).thenReturn(List.of(BOB))
        when(keycloak.fetchAssignees()).thenReturn(List.of(BOB));

        // Ask the directory for the assignee list.
        directory.assigneesFor(assigner());

        // Checks that this call happened on the mock: verify(userService).recordDirectoryUsers(List.of(BOB))
        verify(userService).recordDirectoryUsers(List.of(BOB));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: ADR-018: the list is reused within the TTL and fetched again after it
    @DisplayName("ADR-018: the list is reused within the TTL and fetched again after it")
    // Within 59 seconds the cached list is reused (one Keycloak call); after 60 seconds it is fetched again.
    void cachesForTtl() {
        // Programs the mock: when(keycloak.fetchAssignees()).thenReturn(List.of(BOB))
        when(keycloak.fetchAssignees()).thenReturn(List.of(BOB));

        // Ask the directory for the assignee list.
        directory.assigneesFor(assigner());
        // Move the test clock forward.
        clock.advance(TTL.minusSeconds(1));
        // Ask the directory for the assignee list.
        directory.assigneesFor(assigner());
        // Checks that this call happened on the mock: verify(keycloak, times(1)).fetchAssignees()
        verify(keycloak, times(1)).fetchAssignees();

        // Move the test clock forward.
        clock.advance(Duration.ofSeconds(1));
        // Ask the directory for the assignee list.
        directory.assigneesFor(assigner());
        // Checks that this call happened on the mock: verify(keycloak, times(2)).fetchAssignees()
        verify(keycloak, times(2)).fetchAssignees();
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: Keycloak outage with a cold cache propagates as unavailable (503)
    @DisplayName("Keycloak outage with a cold cache propagates as unavailable (503)")
    // If Keycloak is down and there is nothing cached, the error is passed on (the API answers 503).
    void coldCacheOutagePropagates() {
        // Programs the mock: when(keycloak.fetchAssignees()).thenThrow(new KeycloakUnavailableExce...
        when(keycloak.fetchAssignees()).thenThrow(new KeycloakUnavailableException("down", new RuntimeException()));

        // Assertion: assertThatThrownBy(() -> directory.assigneesFor(assigner()))
        assertThatThrownBy(() -> directory.assigneesFor(assigner()))
                .isInstanceOf(KeycloakUnavailableException.class);
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A-05: an assignee from the directory is accepted
    @DisplayName("A-05: an assignee from the directory is accepted")
    // A person who is in the directory may be assigned.
    void acceptsListedAssignee() {
        // Programs the mock: when(keycloak.fetchAssignees()).thenReturn(List.of(BOB))
        when(keycloak.fetchAssignees()).thenReturn(List.of(BOB));

        // Assertion: assertThatCode(() -> directory.requireAssignable(BOB.id(), assigner())).doesNot...
        assertThatCode(() -> directory.requireAssignable(BOB.id(), assigner())).doesNotThrowAnyException();
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A-05: self-assignment is rejected on assigneeId, even for a user who is also an assignee
    @DisplayName("A-05: self-assignment is rejected on assigneeId, even for a user who is also an assignee")
    // Assigning to yourself is rejected with a message on the assigneeId field.
    void rejectsSelfAssignment() {
        // Local value bobAsAssigner: new Caller(BOB.id(), "bob", "Bob Brown", Role.ASSIGNER).
        Caller bobAsAssigner = new Caller(BOB.id(), "bob", "Bob Brown", Role.ASSIGNER);

        // Assertion: assertThatThrownBy(() -> directory.requireAssignable(BOB.id(), bobAsAssigner))
        assertThatThrownBy(() -> directory.requireAssignable(BOB.id(), bobAsAssigner))
                .isInstanceOf(InvalidFieldException.class)
                .hasMessage("cannot assign a task to yourself");
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: FR-27: a user without the assignee role is rejected on assigneeId
    @DisplayName("FR-27: a user without the assignee role is rejected on assigneeId")
    // A person who is not in the directory (no assignee role) is rejected.
    void rejectsNonAssignee() {
        // Programs the mock: when(keycloak.fetchAssignees()).thenReturn(List.of(BOB))
        when(keycloak.fetchAssignees()).thenReturn(List.of(BOB));

        // Assertion: assertThatThrownBy(() -> directory.requireAssignable(DAVE.id(), assigner()))
        assertThatThrownBy(() -> directory.requireAssignable(DAVE.id(), assigner()))
                .isInstanceOf(InvalidFieldException.class)
                .hasMessage("must be a user with the assignee role");
    }

    // Helper: Alice as the calling assigner.
    private static Caller assigner() {
        // Return the prepared value.
        return new Caller(UUID.fromString("a11ce000-0000-4000-8000-000000000001"), "alice", "Alice Anderson",
                Role.ASSIGNER);
    }

    // Helper: build a directory user from text values.
    private static KeycloakUser user(String id, String username, String fullName) {
        // Gives back new KeycloakUser(UUID.fromString(id), username, fullName).
        return new KeycloakUser(UUID.fromString(id), username, fullName);
    }
}
