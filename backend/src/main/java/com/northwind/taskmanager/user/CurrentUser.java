// Package of this file: com.northwind.taskmanager.user.
package com.northwind.taskmanager.user;

// Our own class Caller (package security).
import com.northwind.taskmanager.security.Caller;
// Our own class Role (package security).
import com.northwind.taskmanager.security.Role;

// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

/** Response of {@code GET /api/me}: who the frontend is talking to and which UI to show. */
// A record doubles as the JSON shape: {"id": "...", "username": "...", "fullName": "...", "role": "ASSIGNER"}.
public record CurrentUser(UUID id, String username, String fullName, Role role) {

    // Copies the caller's data into the response object (kept separate so the API shape can evolve on its own).
    static CurrentUser from(Caller caller) {
        // Gives back new CurrentUser(caller.id(), caller.username(), caller.full....
        return new CurrentUser(caller.id(), caller.username(), caller.fullName(), caller.role());
    }
}
