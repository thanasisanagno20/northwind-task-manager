// Package of this file: com.northwind.taskmanager.user.
package com.northwind.taskmanager.user;

// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

/** A user as read from the Keycloak Admin API. */
// Only the three fields the application needs; everything else Keycloak knows is deliberately ignored.
public record KeycloakUser(UUID id, String username, String fullName) {
}
