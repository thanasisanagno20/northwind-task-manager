package com.northwind.taskmanager.user;

/** The Keycloak Admin API could not be used (unreachable, timed out or refused the service account). */
public class KeycloakUnavailableException extends RuntimeException {

    public KeycloakUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
