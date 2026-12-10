// Package of this file: com.northwind.taskmanager.user.
package com.northwind.taskmanager.user;

// Our own class Caller (package security).
import com.northwind.taskmanager.security.Caller;
// Marks a class as a service: business logic that Spring creates once and injects where needed.
import org.springframework.stereotype.Service;
// Says how a method relates to an already running transaction (join it, or start a new one).
import org.springframework.transaction.annotation.Propagation;
// Runs the method inside a database transaction: all changes succeed together or are rolled back together.
import org.springframework.transaction.annotation.Transactional;

// JDK: source of the current time, replaceable in tests.
import java.time.Clock;
// JDK: an amount of time.
import java.time.Duration;
// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: general group of elements.
import java.util.Collection;
// JDK: a value that may be absent.
import java.util.Optional;

/**
 * Keeps {@code app_user} in step with Keycloak so tasks can reference users by foreign key and show their names
 * without calling Keycloak for every row (ADR-007). All writes are keyed by the Keycloak subject, never the username.
 */
@Service
// Declares the class UserService.
public class UserService {

    /**
     * {@code last_seen_at} is informational, so it is refreshed at most this often; otherwise every API request,
     * including plain reads, would write to the database.
     */
    static final Duration LAST_SEEN_RESOLUTION = Duration.ofMinutes(5);

    // Database access for the local user table.
    private final AppUserRepository repository;
    // The time source; injected (instead of calling Instant.now()) so tests can fix the time.
    private final Clock clock;

    // Method: user service.
    public UserService(AppUserRepository repository, Clock clock) {
        // Stores repository in the field repository.
        this.repository = repository;
        // Stores clock in the field clock.
        this.clock = clock;
    }

    /**
     * Records the caller of an authenticated request. Costs one primary-key read; it writes only when the user is
     * new, their username or name changed in Keycloak, or {@code last_seen_at} is older than
     * {@link #LAST_SEEN_RESOLUTION}.
     */
    @Transactional
    public void recordCaller(Caller caller) {
        // "now" according to the injected clock.
        Instant now = clock.instant();
        // One read by primary key: is this user already stored?
        Optional<AppUser> stored = repository.findById(caller.id());
        // Already stored and nothing worth updating: do no write at all (keeps reads cheap).
        if (stored.isPresent() && isCurrent(stored.get(), caller, now)) {
            // Nothing changed, so skip the database write.
            return;
        }
        // If another (old) row still owns this username, rename that row first so the unique constraint cannot fail.
        repository.releaseUsername(caller.id(), caller.username());
        // Insert the user, or update name/last-seen if the row exists ("upsert").
        repository.upsertSeen(caller.id(), caller.username(), caller.fullName(), now);
    }

    /**
     * Records users read from the Keycloak directory, so a task can be assigned to someone who has never logged in.
     * Runs in its own transaction: the assignee cache relies on these rows being committed, even when the request
     * that triggered the directory refresh is rolled back.
     */
    // REQUIRES_NEW: always start a fresh transaction, independent of the caller's.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordDirectoryUsers(Collection<KeycloakUser> users) {
        // Mirror each directory user into app_user.
        for (KeycloakUser user : users) {
            // Same username-collision protection as above.
            repository.releaseUsername(user.id(), user.username());
            // Insert or refresh without touching last_seen_at (these users may never have logged in).
            repository.upsertKnown(user.id(), user.username(), user.fullName());
        }
    }

    // True when the stored row already matches the token and was seen recently, so no write is needed.
    private static boolean isCurrent(AppUser stored, Caller caller, Instant now) {
        // True only if username and full name are unchanged.
        return stored.getUsername().equals(caller.username())
                && stored.getFullName().equals(caller.fullName())
                // A user created from the directory has no last-seen time yet and must be updated once.
                && stored.getLastSeenAt() != null
                // "Recent" means newer than now minus five minutes.
                && stored.getLastSeenAt().isAfter(now.minus(LAST_SEEN_RESOLUTION));
    }
}
