package com.northwind.taskmanager.user;

import com.northwind.taskmanager.security.Caller;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;

/**
 * Keeps {@code app_user} in step with Keycloak so tasks can reference users by foreign key and show their names
 * without calling Keycloak for every row (ADR-007). All writes are keyed by the Keycloak subject, never the username.
 */
@Service
public class UserService {

    /**
     * {@code last_seen_at} is informational, so it is refreshed at most this often; otherwise every API request,
     * including plain reads, would write to the database.
     */
    static final Duration LAST_SEEN_RESOLUTION = Duration.ofMinutes(5);

    private final AppUserRepository repository;
    private final Clock clock;

    public UserService(AppUserRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /**
     * Records the caller of an authenticated request. Costs one primary-key read; it writes only when the user is
     * new, their username or name changed in Keycloak, or {@code last_seen_at} is older than
     * {@link #LAST_SEEN_RESOLUTION}.
     */
    @Transactional
    public void recordCaller(Caller caller) {
        Instant now = clock.instant();
        Optional<AppUser> stored = repository.findById(caller.id());
        if (stored.isPresent() && isCurrent(stored.get(), caller, now)) {
            return;
        }
        repository.releaseUsername(caller.id(), caller.username());
        repository.upsertSeen(caller.id(), caller.username(), caller.fullName(), now);
    }

    /**
     * Records users read from the Keycloak directory, so a task can be assigned to someone who has never logged in.
     * Runs in its own transaction: the assignee cache relies on these rows being committed, even when the request
     * that triggered the directory refresh is rolled back.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordDirectoryUsers(Collection<KeycloakUser> users) {
        for (KeycloakUser user : users) {
            repository.releaseUsername(user.id(), user.username());
            repository.upsertKnown(user.id(), user.username(), user.fullName());
        }
    }

    private static boolean isCurrent(AppUser stored, Caller caller, Instant now) {
        return stored.getUsername().equals(caller.username())
                && stored.getFullName().equals(caller.fullName())
                && stored.getLastSeenAt() != null
                && stored.getLastSeenAt().isAfter(now.minus(LAST_SEEN_RESOLUTION));
    }
}
