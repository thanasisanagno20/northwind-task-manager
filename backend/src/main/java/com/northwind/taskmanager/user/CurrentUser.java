package com.northwind.taskmanager.user;

import com.northwind.taskmanager.security.Caller;
import com.northwind.taskmanager.security.Role;

import java.util.UUID;

/** Response of {@code GET /api/me}: who the frontend is talking to and which UI to show. */
public record CurrentUser(UUID id, String username, String fullName, Role role) {

    static CurrentUser from(Caller caller) {
        return new CurrentUser(caller.id(), caller.username(), caller.fullName(), caller.role());
    }
}
