package com.northwind.taskmanager.common.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import java.net.URI;

/**
 * Catalogue of RFC 9457 problem types. The {@code type} URI is the machine-readable error code clients switch on
 * (ADR-008); it is an identifier, not a resolvable link.
 */
public enum ProblemType {

    VALIDATION_ERROR("validation-error", "Validation failed", HttpStatus.BAD_REQUEST),
    UNAUTHENTICATED("unauthenticated", "Unauthenticated", HttpStatus.UNAUTHORIZED),
    FORBIDDEN("forbidden", "Forbidden", HttpStatus.FORBIDDEN),
    NOT_FOUND("not-found", "Not found", HttpStatus.NOT_FOUND),
    INVALID_STATUS_TRANSITION("invalid-status-transition", "Invalid status transition", HttpStatus.CONFLICT),
    CONCURRENT_MODIFICATION("concurrent-modification", "Concurrent modification", HttpStatus.CONFLICT),
    KEYCLOAK_UNAVAILABLE("keycloak-unavailable", "Keycloak unavailable", HttpStatus.SERVICE_UNAVAILABLE);

    private static final String BASE_URI = "https://northwind.example/problems/";

    private final URI type;
    private final String title;
    private final HttpStatus status;

    ProblemType(String suffix, String title, HttpStatus status) {
        this.type = URI.create(BASE_URI + suffix);
        this.title = title;
        this.status = status;
    }

    public URI type() {
        return type;
    }

    /** Creates a problem of this type; {@code detail} must be safe to show to the caller. */
    public ProblemDetail toProblem(String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(type);
        problem.setTitle(title);
        return problem;
    }
}
