package com.northwind.taskmanager.user;

import java.util.UUID;

/** A user as read from the Keycloak Admin API. */
// Only the three fields the application needs; everything else Keycloak knows is deliberately ignored.
public record KeycloakUser(UUID id, String username, String fullName) {
}
