package com.northwind.taskmanager.common.error;

import com.northwind.taskmanager.task.InvalidStatusTransitionException;
import com.northwind.taskmanager.task.StaleTaskVersionException;
import com.northwind.taskmanager.task.TaskNotFoundException;
import com.northwind.taskmanager.user.KeycloakUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

/** Translates exceptions into RFC 9457 problem details (ADR-008). */
@RestControllerAdvice
class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(InvalidFieldException.class)
    ProblemDetail handleInvalidField(InvalidFieldException exception) {
        return validationProblem(List.of(exception.toViolation()));
    }

    @ExceptionHandler(TaskNotFoundException.class)
    ProblemDetail handleTaskNotFound(TaskNotFoundException exception) {
        return ProblemType.NOT_FOUND.toProblem(exception.getMessage());
    }

    @ExceptionHandler(InvalidStatusTransitionException.class)
    ProblemDetail handleInvalidTransition(InvalidStatusTransitionException exception) {
        ProblemDetail problem = ProblemType.INVALID_STATUS_TRANSITION.toProblem(exception.getMessage());
        problem.setProperty("currentStatus", exception.getCurrentStatus());
        problem.setProperty("allowedTransitions", exception.getAllowedTransitions());
        return problem;
    }

    @ExceptionHandler(StaleTaskVersionException.class)
    ProblemDetail handleStaleVersion(StaleTaskVersionException exception) {
        return ProblemType.CONCURRENT_MODIFICATION.toProblem(exception.getMessage());
    }

    @ExceptionHandler(KeycloakUnavailableException.class)
    ProblemDetail handleKeycloakUnavailable(KeycloakUnavailableException exception) {
        log.warn("Keycloak Admin API unavailable: {}", exception.getCause().toString());
        return ProblemType.KEYCLOAK_UNAVAILABLE.toProblem(
                "The user directory is temporarily unavailable. Please try again shortly.");
    }

    private static ProblemDetail validationProblem(List<FieldViolation> violations) {
        ProblemDetail problem = ProblemType.VALIDATION_ERROR.toProblem("The request contains invalid fields.");
        problem.setProperty("errors", violations);
        return problem;
    }
}
