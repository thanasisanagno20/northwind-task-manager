package com.northwind.taskmanager.common.error;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.northwind.taskmanager.task.InvalidStatusTransitionException;
import com.northwind.taskmanager.task.StaleTaskVersionException;
import com.northwind.taskmanager.task.TaskNotFoundException;
import com.northwind.taskmanager.user.KeycloakUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.lang.Nullable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Translates exceptions into RFC 9457 problem details (ADR-008): one body shape for every error, typed by a
 * {@link ProblemType} URI, with an {@code errors} list of field violations for 400. Responses never contain stack
 * traces, SQL or exception messages from libraries.
 *
 * <p>401 and 403 from the filter chain are rendered by the security handlers; this advice only ever passes security
 * exceptions on, so they cannot be turned into a 500.
 */
@RestControllerAdvice
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final URI ABOUT_BLANK = URI.create("about:blank");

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

    /** Two writers raced past the explicit version check (e.g. concurrent status changes); Hibernate caught it. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail handleOptimisticLock(OptimisticLockingFailureException exception) {
        return ProblemType.CONCURRENT_MODIFICATION.toProblem(
                "The task was modified by someone else. Reload it and try again.");
    }

    @ExceptionHandler(KeycloakUnavailableException.class)
    ProblemDetail handleKeycloakUnavailable(KeycloakUnavailableException exception) {
        log.warn("Keycloak Admin API unavailable: {}", exception.getCause().toString());
        return ProblemType.KEYCLOAK_UNAVAILABLE.toProblem(
                "The user directory is temporarily unavailable. Please try again shortly.");
    }

    /**
     * Method security throws these after the filter chain has run. Re-throwing hands them back to Spring Security's
     * exception translation (403/401 with the usual body) instead of letting the catch-all below report a 500.
     */
    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
    void rethrowSecurityException(RuntimeException exception) {
        throw exception;
    }

    /** Anything unexpected: log it with a correlation id and tell the client only that id. */
    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception exception) {
        String correlationId = UUID.randomUUID().toString();
        log.error("Unexpected error, correlationId={}", correlationId, exception);
        ProblemDetail problem = ProblemType.INTERNAL_ERROR.toProblem(
                "An unexpected error occurred. Please quote reference " + correlationId + " when reporting it.");
        problem.setProperty("correlationId", correlationId);
        return problem;
    }

    /** Bean Validation failures on a request body: one entry per invalid field. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        List<FieldViolation> violations = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldViolation(error.getField(), messageOf(error)))
                .toList();
        return handleExceptionInternal(exception, validationProblem(violations), headers, status, request);
    }

    /**
     * Unparseable bodies. When Jackson can tell which property was wrong (bad enum, UUID, date or number), the field
     * is named so the client can show the error next to the input; plain syntax errors get an empty list.
     */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException exception,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        List<FieldViolation> violations = List.of();
        String detail = "The request body is missing or is not valid JSON.";
        if (exception.getCause() instanceof JsonMappingException mappingException
                && !mappingException.getPath().isEmpty()) {
            violations = List.of(new FieldViolation(jsonPath(mappingException), expectation(mappingException)));
            detail = "The request contains invalid fields.";
        } else if (exception.getCause() instanceof JsonProcessingException) {
            detail = "The request body is not valid JSON.";
        }
        ProblemDetail problem = validationProblem(violations);
        problem.setDetail(detail);
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    /** Query parameters and path variables that cannot be converted, e.g. {@code ?status=SOON} or {@code /tasks/x}. */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException exception, HttpHeaders headers,
                                                        HttpStatusCode status, WebRequest request) {
        FieldViolation violation =
                new FieldViolation(exception.getPropertyName(), expectation(exception.getRequiredType()));
        return handleExceptionInternal(exception, validationProblem(List.of(violation)), headers, status, request);
    }

    /** Gives problems that Spring MVC builds itself (405, 415, unknown path, ...) our type URIs as well. */
    @Override
    protected ResponseEntity<Object> createResponseEntity(@Nullable Object body, HttpHeaders headers,
                                                          HttpStatusCode statusCode, WebRequest request) {
        if (body instanceof ProblemDetail problem && ABOUT_BLANK.equals(problem.getType())) {
            ProblemType.defaultForStatus(statusCode.value()).ifPresent(type -> {
                type.applyTo(problem);
                if (type == ProblemType.VALIDATION_ERROR) {
                    problem.setProperty("errors", List.of());
                }
            });
        }
        return super.createResponseEntity(body, headers, statusCode, request);
    }

    private static ProblemDetail validationProblem(List<FieldViolation> violations) {
        ProblemDetail problem = ProblemType.VALIDATION_ERROR.toProblem("The request contains invalid fields.");
        problem.setProperty("errors", violations);
        return problem;
    }

    private static String messageOf(FieldError error) {
        return error.getDefaultMessage() != null ? error.getDefaultMessage() : "is invalid";
    }

    /** {@code dueDate}, or {@code items[2].name} for nested properties. */
    private static String jsonPath(JsonMappingException exception) {
        StringBuilder path = new StringBuilder();
        for (JsonMappingException.Reference reference : exception.getPath()) {
            if (reference.getFieldName() != null) {
                path.append(path.isEmpty() ? "" : ".").append(reference.getFieldName());
            } else {
                path.append('[').append(reference.getIndex()).append(']');
            }
        }
        return path.toString();
    }

    private static String expectation(JsonMappingException exception) {
        return exception instanceof MismatchedInputException mismatch
                ? expectation(mismatch.getTargetType())
                : "has an invalid value";
    }

    private static String expectation(@Nullable Class<?> targetType) {
        if (targetType == null) {
            return "has an invalid value";
        }
        if (targetType.isEnum()) {
            return "must be one of " + Arrays.toString(targetType.getEnumConstants());
        }
        if (targetType == UUID.class) {
            return "must be a valid UUID";
        }
        if (targetType == LocalDate.class) {
            return "must be a date in the format YYYY-MM-DD";
        }
        if (Number.class.isAssignableFrom(targetType) || targetType == long.class || targetType == int.class) {
            return "must be a number";
        }
        return "has an invalid value";
    }
}
