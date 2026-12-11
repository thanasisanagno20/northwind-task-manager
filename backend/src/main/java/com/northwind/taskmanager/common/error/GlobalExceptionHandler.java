// Package of this file: com.northwind.taskmanager.common.error.
package com.northwind.taskmanager.common.error;

// Jackson exceptions: they tell us WHICH JSON field could not be read.
import com.fasterxml.jackson.core.JsonProcessingException;
// Jackson: JSON is valid but does not fit the target type.
import com.fasterxml.jackson.databind.JsonMappingException;
// Jackson: a JSON value has the wrong type for its field.
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
// Our own class InvalidStatusTransitionException (package task).
import com.northwind.taskmanager.task.InvalidStatusTransitionException;
// Our own class StaleTaskVersionException (package task).
import com.northwind.taskmanager.task.StaleTaskVersionException;
// Our own class TaskNotFoundException (package task).
import com.northwind.taskmanager.task.TaskNotFoundException;
// Our own class KeycloakUnavailableException (package user).
import com.northwind.taskmanager.user.KeycloakUnavailableException;
// Logging handle for the class (SLF4J or Logback flavour, see usage).
import org.slf4j.Logger;
// SLF4J: creates a logger for a class.
import org.slf4j.LoggerFactory;
// Thrown when a URL/query value cannot be converted (for example "abc" to a number).
import org.springframework.beans.TypeMismatchException;
// Thrown by the database layer when optimistic locking detects a concurrent change.
import org.springframework.dao.OptimisticLockingFailureException;
// Spring: HTTP header names and values.
import org.springframework.http.HttpHeaders;
// Spring: any HTTP status code value.
import org.springframework.http.HttpStatusCode;
// Spring: RFC 9457 error body (application/problem+json).
import org.springframework.http.ProblemDetail;
// Spring: full HTTP response (status, headers, body).
import org.springframework.http.ResponseEntity;
// Thrown when the request body cannot be read at all.
import org.springframework.http.converter.HttpMessageNotReadableException;
// Spring: marks a value that may be null.
import org.springframework.lang.Nullable;
// Spring Security: caller is authenticated but not allowed (403).
import org.springframework.security.access.AccessDeniedException;
// Spring Security: authentication failed (401).
import org.springframework.security.core.AuthenticationException;
// Spring: validation error on one field.
import org.springframework.validation.FieldError;
// Thrown when @Valid validation of a request body fails.
import org.springframework.web.bind.MethodArgumentNotValidException;
// Marks a method that handles one kind of exception.
import org.springframework.web.bind.annotation.ExceptionHandler;
// A class whose @ExceptionHandler methods apply to ALL controllers.
import org.springframework.web.bind.annotation.RestControllerAdvice;
// Spring MVC: generic web request.
import org.springframework.web.context.request.WebRequest;
// Spring's base class that already handles the standard MVC exceptions; we override the ones we want to customise.
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

// JDK: a web address.
import java.net.URI;
// JDK: a calendar date without time or zone.
import java.time.LocalDate;
// JDK: helpers for arrays.
import java.util.Arrays;
// JDK: ordered collection.
import java.util.List;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

/**
 * Translates exceptions into RFC 9457 problem details (ADR-008): one body shape for every error, typed by a
 * {@link ProblemType} URI, with an {@code errors} list of field violations for 400. Responses never contain stack
 * traces, SQL or exception messages from libraries.
 *
 * <p>401 and 403 from the filter chain are rendered by the security handlers; this advice only ever passes security
 * exceptions on, so they cannot be turned into a 500.
 */
// One central place for error responses, so controllers and services just throw exceptions.
@RestControllerAdvice
// Declares the class GlobalExceptionHandler (it implements/extends: ResponseEntityExceptionHandler).
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    // Constant log = LoggerFactory.getLogger(GlobalExceptionHandler.cl....
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    // The default "type" Spring uses when none is set; we detect it to replace it with our own type URIs.
    private static final URI ABOUT_BLANK = URI.create("about:blank");

    // A single invalid field found while processing (for example "cannot assign a task to yourself") -> 400.
    @ExceptionHandler(InvalidFieldException.class)
    ProblemDetail handleInvalidField(InvalidFieldException exception) {
        // Gives back validationProblem(List.of(exception.toViolation())).
        return validationProblem(List.of(exception.toViolation()));
    }

    // Task missing or not visible -> 404.
    @ExceptionHandler(TaskNotFoundException.class)
    ProblemDetail handleTaskNotFound(TaskNotFoundException exception) {
        // Gives back ProblemType.NOT_FOUND.toProblem(exception.getMessage()).
        return ProblemType.NOT_FOUND.toProblem(exception.getMessage());
    }

    // Status change not allowed -> 409, with extra fields the UI can use.
    @ExceptionHandler(InvalidStatusTransitionException.class)
    ProblemDetail handleInvalidTransition(InvalidStatusTransitionException exception) {
        // Local value problem: ProblemType.INVALID_STATUS_TRANSITION.toProblem(exception.getMessage(....
        ProblemDetail problem = ProblemType.INVALID_STATUS_TRANSITION.toProblem(exception.getMessage());
        // Extra properties appear as additional JSON fields in the error body.
        problem.setProperty("currentStatus", exception.getCurrentStatus());
        // Tell the client which status changes it may try instead.
        problem.setProperty("allowedTransitions", exception.getAllowedTransitions());
        // Gives the value of problem back to the caller.
        return problem;
    }

    // The client's version is older than the stored one -> 409.
    @ExceptionHandler(StaleTaskVersionException.class)
    ProblemDetail handleStaleVersion(StaleTaskVersionException exception) {
        // Gives back ProblemType.CONCURRENT_MODIFICATION.toProblem(exception.get....
        return ProblemType.CONCURRENT_MODIFICATION.toProblem(exception.getMessage());
    }

    /** Two writers raced past the explicit version check (e.g. concurrent status changes); Hibernate caught it. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail handleOptimisticLock(OptimisticLockingFailureException exception) {
        // Fixed text on purpose: the library's own message may contain SQL details.
        return ProblemType.CONCURRENT_MODIFICATION.toProblem(
                "The task was modified by someone else. Reload it and try again.");
    }

    // Keycloak could not be reached -> 503 (not 500: the problem is a dependency, and retrying later may work).
    @ExceptionHandler(KeycloakUnavailableException.class)
    ProblemDetail handleKeycloakUnavailable(KeycloakUnavailableException exception) {
        // Log the real cause for operators; the client only gets a generic message.
        // The cause is normally set, but fall back to the exception itself so logging can never throw a NullPointerException.
        Throwable cause = exception.getCause() != null ? exception.getCause() : exception;
        // Log the real cause for operators; the client only gets a generic 503.
        log.warn("Keycloak Admin API unavailable: {}", cause.toString());
        // Answer 503 keycloak-unavailable.
        return ProblemType.KEYCLOAK_UNAVAILABLE.toProblem(
                "The user directory is temporarily unavailable. Please try again shortly.");
    }

    /**
     * Method security throws these after the filter chain has run. Re-throwing hands them back to Spring Security's
     * exception translation (403/401 with the usual body) instead of letting the catch-all below report a 500.
     */
    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
    void rethrowSecurityException(RuntimeException exception) {
        // Not ours to handle (for example Spring's own 4xx): rethrow so the framework handles it.
        throw exception;
    }

    /** Anything unexpected: log it with a correlation id and tell the client only that id. */
    // The "safety net": a bug or an unforeseen failure becomes a 500 without leaking internals.
    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception exception) {
        // A random id that appears both in the log and in the response, so support can find the stack trace.
        String correlationId = UUID.randomUUID().toString();
        // Log the full stack trace with a correlation id so support can find it.
        log.error("Unexpected error, correlationId={}", correlationId, exception);
        // Build the generic 500 body without any internal detail.
        ProblemDetail problem = ProblemType.INTERNAL_ERROR.toProblem(
                "An unexpected error occurred. Please quote reference " + correlationId + " when reporting it.");
        // Give the client the same id that is in the log.
        problem.setProperty("correlationId", correlationId);
        // Gives the value of problem back to the caller.
        return problem;
    }

    /** Bean Validation failures on a request body: one entry per invalid field. */
    @Override
    // Handles request bodies that fail validation (400 with one entry per bad field).
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        // Convert each failed validation rule to {field, message}.
        List<FieldViolation> violations = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldViolation(error.getField(), messageOf(error)))
                .toList();
        // Gives back handleExceptionInternal(exception, validationProblem(violat....
        return handleExceptionInternal(exception, validationProblem(violations), headers, status, request);
    }

    /**
     * Unparseable bodies. When Jackson can tell which property was wrong (bad enum, UUID, date or number), the field
     * is named so the client can show the error next to the input; plain syntax errors get an empty list.
     */
    @Override
    // Handles bodies that are not valid JSON or have wrong field types (400).
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException exception,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        // Local value violations: List.of().
        List<FieldViolation> violations = List.of();
        // Local value detail: "The request body is missing or is not valid JSON.".
        String detail = "The request body is missing or is not valid JSON.";
        // Jackson knows the field (for example dueDate had text that is not a date).
        if (exception.getCause() instanceof JsonMappingException mappingException
                && !mappingException.getPath().isEmpty()) {
            // A field has the wrong type: report which field and what was expected.
            violations = List.of(new FieldViolation(jsonPath(mappingException), expectation(mappingException)));
            // Message for the wrong-type case.
            detail = "The request contains invalid fields.";
        // The body is not even syntactically valid JSON.
        } else if (exception.getCause() instanceof JsonProcessingException) {
            // Message for broken JSON.
            detail = "The request body is not valid JSON.";
        }
        // Local value problem: validationProblem(violations).
        ProblemDetail problem = validationProblem(violations);
        // Put the chosen message in the response.
        problem.setDetail(detail);
        // Gives back handleExceptionInternal(exception, problem, headers, status....
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    /** Query parameters and path variables that cannot be converted, e.g. {@code ?status=SOON} or {@code /tasks/x}. */
    @Override
    // Handles a path or query value of the wrong type, such as a non-numeric task id (400).
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException exception, HttpHeaders headers,
                                                        HttpStatusCode status, WebRequest request) {
        // Describe the problem as one field error named after the parameter.
        FieldViolation violation =
                new FieldViolation(exception.getPropertyName(), expectation(exception.getRequiredType()));
        // Gives back handleExceptionInternal(exception, validationProblem(List.o....
        return handleExceptionInternal(exception, validationProblem(List.of(violation)), headers, status, request);
    }

    /** Gives problems that Spring MVC builds itself (405, 415, unknown path, ...) our type URIs as well. */
    @Override
    // Runs for every error Spring itself produces, so they all get the same problem+json shape.
    protected ResponseEntity<Object> createResponseEntity(@Nullable Object body, HttpHeaders headers,
                                                          HttpStatusCode statusCode, WebRequest request) {
        // Only touch problems that still have Spring's default type.
        if (body instanceof ProblemDetail problem && ABOUT_BLANK.equals(problem.getType())) {
            // Look up our own type for this status code (404, 405, 415, ...), if we defined one.
            ProblemType.defaultForStatus(statusCode.value()).ifPresent(type -> {
                // Fill type, title and status from the matching problem type.
                type.applyTo(problem);
                // A 400 must always carry an "errors" array, even if empty, so clients can rely on it.
                if (type == ProblemType.VALIDATION_ERROR) {
                    // Always include an errors list, empty when there are no field errors.
                    problem.setProperty("errors", List.of());
                }
            });
        }
        // Gives back super.createResponseEntity(body, headers, statusCode, reque....
        return super.createResponseEntity(body, headers, statusCode, request);
    }

    // Builds the standard 400 body with its list of field errors.
    private static ProblemDetail validationProblem(List<FieldViolation> violations) {
        // Local value problem: ProblemType.VALIDATION_ERROR.toProblem("The request contains invalid ....
        ProblemDetail problem = ProblemType.VALIDATION_ERROR.toProblem("The request contains invalid fields.");
        // Attach the list of field errors.
        problem.setProperty("errors", violations);
        // Gives the value of problem back to the caller.
        return problem;
    }

    // The validation annotation's message, or a generic one if it has none.
    private static String messageOf(FieldError error) {
        // Gives back error.getDefaultMessage() != null ? error.getDefaultMessage....
        return error.getDefaultMessage() != null ? error.getDefaultMessage() : "is invalid";
    }

    /** {@code dueDate}, or {@code items[2].name} for nested properties. */
    private static String jsonPath(JsonMappingException exception) {
        // Local value path: new StringBuilder().
        StringBuilder path = new StringBuilder();
        // Jackson reports the path as a list of steps: field names and array indexes.
        for (JsonMappingException.Reference reference : exception.getPath()) {
            // Condition: reference.getFieldName() != null.
            if (reference.getFieldName() != null) {
                // Field names are joined with dots (a dot is added only after the first part).
                path.append(path.isEmpty() ? "" : ".").append(reference.getFieldName());
            } else {
                // Array positions are written as [index].
                path.append('[').append(reference.getIndex()).append(']');
            }
        }
        // Gives back path.toString().
        return path.toString();
    }

    // Describes what was expected for a field Jackson could not convert.
    private static String expectation(JsonMappingException exception) {
        // Only a type mismatch carries a field path and an expected type.
        return exception instanceof MismatchedInputException mismatch
                ? expectation(mismatch.getTargetType())
                : "has an invalid value";
    }

    // Turns the Java type into an understandable message for the API user.
    private static String expectation(@Nullable Class<?> targetType) {
        // Condition: targetType == null.
        if (targetType == null) {
            // Gives back "has an invalid value".
            return "has an invalid value";
        }
        // Enums: list the allowed values.
        if (targetType.isEnum()) {
            // Gives back "must be one of " + Arrays.toString(targetType.getEnumConst....
            return "must be one of " + Arrays.toString(targetType.getEnumConstants());
        }
        // Condition: targetType == UUID.class.
        if (targetType == UUID.class) {
            // Gives back "must be a valid UUID".
            return "must be a valid UUID";
        }
        // Condition: targetType == LocalDate.class.
        if (targetType == LocalDate.class) {
            // Gives back "must be a date in the format YYYY-MM-DD".
            return "must be a date in the format YYYY-MM-DD";
        }
        // Condition: Number.class.isAssignableFrom(targetType) || targetType == long.class....
        if (Number.class.isAssignableFrom(targetType) || targetType == long.class || targetType == int.class) {
            // Gives back "must be a number".
            return "must be a number";
        }
        // Gives back "has an invalid value".
        return "has an invalid value";
    }
}
