package com.northwind.taskmanager.user;

import java.util.UUID;

/** A user as shown inside other resources (assignee, creator) and in the assignee picker. */
public record UserRef(UUID id, String username, String fullName) {

    static UserRef from(KeycloakUser user) {
        return new UserRef(user.id(), user.username(), user.fullName());
    }
}
