package com.northwind.taskmanager.user;

import java.util.UUID;

/** A user as read from the Keycloak Admin API. */
public record KeycloakUser(UUID id, String username, String fullName) {
}
