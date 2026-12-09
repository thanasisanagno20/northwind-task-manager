package com.northwind.taskmanager.user;

import com.northwind.taskmanager.security.Caller;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Collection;

/**
 * Keeps {@code app_user} in step with Keycloak so tasks can reference users by foreign key and show their names
 * without calling Keycloak for every row (ADR-007). All writes are keyed by the Keycloak subject, never the username.
 */
@Service
public class UserService {

    private final AppUserRepository repository;
    private final Clock clock;

    public UserService(AppUserRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** Records the caller of an authenticated request, refreshing username and name from the token. */
    @Transactional
    public void recordCaller(Caller caller) {
        repository.releaseUsername(caller.id(), caller.username());
        repository.upsertSeen(caller.id(), caller.username(), caller.fullName(), clock.instant());
    }

    /**
     * Records users read from the Keycloak directory, so a task can be assigned to someone who has never logged in.
     */
    @Transactional
    public void recordDirectoryUsers(Collection<KeycloakUser> users) {
        for (KeycloakUser user : users) {
            repository.releaseUsername(user.id(), user.username());
            repository.upsertKnown(user.id(), user.username(), user.fullName());
        }
    }
}
