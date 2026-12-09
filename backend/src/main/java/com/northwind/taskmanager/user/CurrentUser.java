package com.northwind.taskmanager.user;

import com.northwind.taskmanager.security.Caller;
import com.northwind.taskmanager.security.Role;

import java.util.UUID;

/** Response of {@code GET /api/me}: who the frontend is talking to and which UI to show. */
// A record doubles as the JSON shape: {"id": "...", "username": "...", "fullName": "...", "role": "ASSIGNER"}.
public record CurrentUser(UUID id, String username, String fullName, Role role) {

    // Copies the caller's data into the response object (kept separate so the API shape can evolve on its own).
    static CurrentUser from(Caller caller) {
        return new CurrentUser(caller.id(), caller.username(), caller.fullName(), caller.role());
    }
}
