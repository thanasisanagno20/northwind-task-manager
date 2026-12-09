package com.northwind.taskmanager.user;

import com.northwind.taskmanager.common.error.InvalidFieldException;
import com.northwind.taskmanager.security.Caller;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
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
public class AssigneeDirectory {

    private static final String ASSIGNEE_FIELD = "assigneeId";

    private static final Comparator<KeycloakUser> BY_FULL_NAME =
            Comparator.comparing(KeycloakUser::fullName, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(KeycloakUser::username);

    private final KeycloakAdminClient keycloakAdminClient;
    private final UserService userService;
    private final Clock clock;
    private final Duration cacheTtl;
    /** Replaced as a whole, never mutated, so readers need no lock. */
    private volatile Snapshot snapshot;

    public AssigneeDirectory(KeycloakAdminClient keycloakAdminClient, UserService userService, Clock clock,
                             KeycloakAdminProperties properties) {
        this.keycloakAdminClient = keycloakAdminClient;
        this.userService = userService;
        this.clock = clock;
        this.cacheTtl = properties.assigneeCacheTtl();
    }

    /**
     * Assignees the caller may pick, sorted by full name. The caller is excluded because nobody may assign a task to
     * themselves, even a user who holds both roles.
     */
    @PreAuthorize("hasRole('ASSIGNER')")
    public List<UserRef> assigneesFor(Caller caller) {
        return currentAssignees().stream()
                .filter(user -> !user.id().equals(caller.id()))
                .sorted(BY_FULL_NAME)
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
        if (assigneeId.equals(caller.id())) {
            throw new InvalidFieldException(ASSIGNEE_FIELD, "cannot assign a task to yourself");
        }
        boolean isAssignee = currentAssignees().stream().anyMatch(user -> user.id().equals(assigneeId));
        if (!isAssignee) {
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
        Instant now = clock.instant();
        Snapshot current = snapshot;
        if (current != null && now.isBefore(current.fetchedAt().plus(cacheTtl))) {
            return current.assignees();
        }
        List<KeycloakUser> assignees = keycloakAdminClient.fetchAssignees();
        userService.recordDirectoryUsers(assignees);
        snapshot = new Snapshot(List.copyOf(assignees), now);
        return assignees;
    }

    private record Snapshot(List<KeycloakUser> assignees, Instant fetchedAt) {
    }
}
