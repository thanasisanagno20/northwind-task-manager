// Package of this file: com.northwind.taskmanager.user.
package com.northwind.taskmanager.user;

// Our own class InvalidFieldException (package common.error).
import com.northwind.taskmanager.common.error.InvalidFieldException;
// Our own class Caller (package security).
import com.northwind.taskmanager.security.Caller;
// Lets us put an access rule directly on a method ("only ASSIGNER may call this").
import org.springframework.security.access.prepost.PreAuthorize;
// Spring: managed bean holding business logic.
import org.springframework.stereotype.Service;

// JDK: source of the current time, replaceable in tests.
import java.time.Clock;
// JDK: an amount of time.
import java.time.Duration;
// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: defines an ordering.
import java.util.Comparator;
// JDK: ordered collection.
import java.util.List;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

/**
 * The set of users a task may be assigned to: Keycloak users with the {@code assignee} realm role (A-05).
 *
 * <p>The list is cached for a short TTL because every create/update validates against it and Keycloak needs 1 + N
 * calls to produce it. Names may therefore be up to one TTL stale (ADR-007). When the cache is cold or expired and
 * Keycloak cannot be reached, {@link KeycloakUnavailableException} propagates (503) rather than serving an empty list,
 * which would look like "nobody can be assigned".
 */
@Service
// Declares the class AssigneeDirectory.
public class AssigneeDirectory {

    // Name of the request field that errors are reported against (shown next to the form field in the UI).
    private static final String ASSIGNEE_FIELD = "assigneeId";

    // Sort by display name ignoring upper/lower case; ties are broken by username so the order is always stable.
    private static final Comparator<KeycloakUser> BY_FULL_NAME =
            Comparator.comparing(KeycloakUser::fullName, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(KeycloakUser::username);

    // Talks to Keycloak's Admin API.
    private final KeycloakAdminClient keycloakAdminClient;
    // Used to store the fetched users locally.
    private final UserService userService;
    // Field clock of type Clock.
    private final Clock clock;
    // How long a fetched list is reused (from configuration).
    private final Duration cacheTtl;
    /** Replaced as a whole, never mutated, so readers need no lock. */
    // volatile: a new value written by one thread is immediately visible to all other threads.
    private volatile Snapshot snapshot;

    // Constructor: Spring injects the Keycloak client, user service, clock and settings.
    public AssigneeDirectory(KeycloakAdminClient keycloakAdminClient, UserService userService, Clock clock,
                             KeycloakAdminProperties properties) {
        // Stores keycloakAdminClient in the field keycloakAdminClient.
        this.keycloakAdminClient = keycloakAdminClient;
        // Stores userService in the field userService.
        this.userService = userService;
        // Stores clock in the field clock.
        this.clock = clock;
        // Stores properties.assigneeCacheTtl() in the field cacheTtl.
        this.cacheTtl = properties.assigneeCacheTtl();
    }

    /**
     * Assignees the caller may pick, sorted by full name. The caller is excluded because nobody may assign a task to
     * themselves, even a user who holds both roles.
     */
    // Second line of defence: the URL rule in SecurityConfig already requires the assigner role.
    @PreAuthorize("hasRole('ASSIGNER')")
    public List<UserRef> assigneesFor(Caller caller) {
        // Look the id up in the current list of assignees.
        return currentAssignees().stream()
                // Remove the caller from the choices.
                .filter(user -> !user.id().equals(caller.id()))
                // Alphabetical order for the dropdown.
                .sorted(BY_FULL_NAME)
                // Convert to the small response type.
                .map(UserRef::from)
                .toList();
    }

    /**
     * Rejects an assignee that is the caller or does not hold the assignee role (A-05, FR-27). Such an id is a
     * client error on the {@code assigneeId} field, not a missing resource, hence 400 rather than 404.
     *
     * <p>On success the assignee's {@code app_user} row is guaranteed to exist (see {@link #currentAssignees()}),
     * so a task may reference it. Call this outside a database transaction: it may wait on the Admin API.
     */
    public void requireAssignable(UUID assigneeId, Caller caller) {
        // Product rule: nobody assigns a task to themselves.
        if (assigneeId.equals(caller.id())) {
            // Stops with the error InvalidFieldException(ASSIGNEE_FIELD, "cannot assign a task....
            throw new InvalidFieldException(ASSIGNEE_FIELD, "cannot assign a task to yourself");
        }
        // The id must belong to someone in the current list of assignees.
        boolean isAssignee = currentAssignees().stream().anyMatch(user -> user.id().equals(assigneeId));
        // Condition: !isAssignee.
        if (!isAssignee) {
            // Stops with the error InvalidFieldException(ASSIGNEE_FIELD, "must be a user with ....
            throw new InvalidFieldException(ASSIGNEE_FIELD, "must be a user with the assignee role");
        }
    }

    /**
     * Returns the cached assignees, refreshing them from Keycloak when the TTL has passed.
     *
     * <p>The Admin API calls run without a lock or an open transaction, so a slow Keycloak never blocks other
     * requests or holds a database connection; two concurrent refreshes are harmless. The fetched users are mirrored
     * in their own committed transaction before the snapshot is published, so every cached assignee has a row in
     * {@code app_user} even if the request that triggered the refresh later fails and rolls back.
     */
    private List<KeycloakUser> currentAssignees() {
        // Local value now: clock.instant().
        Instant now = clock.instant();
        // Read the field once into a local variable so a concurrent replacement cannot change it under our feet.
        Snapshot current = snapshot;
        // Cache hit: the snapshot exists and is younger than the TTL.
        if (current != null && now.isBefore(current.fetchedAt().plus(cacheTtl))) {
            // Gives back current.assignees().
            return current.assignees();
        }
        // Cache miss: ask Keycloak (this may throw KeycloakUnavailableException, which becomes HTTP 503).
        List<KeycloakUser> assignees = keycloakAdminClient.fetchAssignees();
        // Store the users in our database first, so tasks can point at them with a foreign key.
        userService.recordDirectoryUsers(assignees);
        // Publish the new snapshot; List.copyOf makes it immutable so readers cannot change it.
        snapshot = new Snapshot(List.copyOf(assignees), now);
        // Gives the value of assignees back to the caller.
        return assignees;
    }

    // The cached value: the list and the moment it was fetched.
    private record Snapshot(List<KeycloakUser> assignees, Instant fetchedAt) {
    }
}
