package com.northwind.taskmanager.common.error;

import com.northwind.taskmanager.task.TaskNotFoundException;
import com.northwind.taskmanager.user.KeycloakUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Translates exceptions into RFC 9457 problem details (ADR-008). */
@RestControllerAdvice
class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(TaskNotFoundException.class)
    ProblemDetail handleTaskNotFound(TaskNotFoundException exception) {
        return ProblemType.NOT_FOUND.toProblem(exception.getMessage());
    }

    @ExceptionHandler(KeycloakUnavailableException.class)
    ProblemDetail handleKeycloakUnavailable(KeycloakUnavailableException exception) {
        log.warn("Keycloak Admin API unavailable: {}", exception.getCause().toString());
        return ProblemType.KEYCLOAK_UNAVAILABLE.toProblem(
                "The user directory is temporarily unavailable. Please try again shortly.");
    }
}
