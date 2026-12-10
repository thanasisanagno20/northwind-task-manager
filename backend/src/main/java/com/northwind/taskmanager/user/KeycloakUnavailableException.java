// Package of this file: com.northwind.taskmanager.user.
package com.northwind.taskmanager.user;

/** The Keycloak Admin API could not be used (unreachable, timed out or refused the service account). */
// RuntimeException = unchecked: callers are not forced to catch it; GlobalExceptionHandler turns it into HTTP 503.
public class KeycloakUnavailableException extends RuntimeException {

    // "cause" keeps the original low-level error so the logs show what really went wrong.
    public KeycloakUnavailableException(String message, Throwable cause) {
        // Keep the original error as the cause for the log.
        super(message, cause);
    }
}
