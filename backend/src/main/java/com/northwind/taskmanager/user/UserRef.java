package com.northwind.taskmanager.user;

// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

/** A user as shown inside other resources (assignee, creator) and in the assignee picker. */
// A small "reference" to a user: enough to display a name, without exposing anything else about the account.
public record UserRef(UUID id, String username, String fullName) {

    // From a locally stored user (used when a task is shown).
    public static UserRef from(AppUser user) {
        return new UserRef(user.getId(), user.getUsername(), user.getFullName());
    }

    // From a user read live from Keycloak (used for the assignee picker).
    static UserRef from(KeycloakUser user) {
        return new UserRef(user.id(), user.username(), user.fullName());
    }
}
