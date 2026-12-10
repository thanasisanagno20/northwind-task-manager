package com.northwind.taskmanager.common.error;

// Spring: HTTP status codes.
import org.springframework.http.HttpStatus;
// Spring: RFC 9457 error body (application/problem+json).
import org.springframework.http.ProblemDetail;

// JDK: a web address.
import java.net.URI;
// JDK: a value that may be absent.
import java.util.Optional;

/**
 * Catalogue of RFC 9457 problem types. The {@code type} URI is the machine-readable error code clients switch on
 * (ADR-008); it is an identifier, not a resolvable link.
 */
public enum ProblemType {

    // Each constant: URI suffix, short human title, HTTP status.
    VALIDATION_ERROR("validation-error", "Validation failed", HttpStatus.BAD_REQUEST),
    UNAUTHENTICATED("unauthenticated", "Unauthenticated", HttpStatus.UNAUTHORIZED),
    FORBIDDEN("forbidden", "Forbidden", HttpStatus.FORBIDDEN),
    NOT_FOUND("not-found", "Not found", HttpStatus.NOT_FOUND),
    METHOD_NOT_ALLOWED("method-not-allowed", "Method not allowed", HttpStatus.METHOD_NOT_ALLOWED),
    NOT_ACCEPTABLE("not-acceptable", "Not acceptable", HttpStatus.NOT_ACCEPTABLE),
    INVALID_STATUS_TRANSITION("invalid-status-transition", "Invalid status transition", HttpStatus.CONFLICT),
    CONCURRENT_MODIFICATION("concurrent-modification", "Concurrent modification", HttpStatus.CONFLICT),
    UNSUPPORTED_MEDIA_TYPE("unsupported-media-type", "Unsupported media type", HttpStatus.UNSUPPORTED_MEDIA_TYPE),
    INTERNAL_ERROR("internal-error", "Internal error", HttpStatus.INTERNAL_SERVER_ERROR),
    KEYCLOAK_UNAVAILABLE("keycloak-unavailable", "Keycloak unavailable", HttpStatus.SERVICE_UNAVAILABLE);

    // Prefix of every type URI. "example" is a reserved domain, so it can never point at a real site.
    private static final String BASE_URI = "https://northwind.example/problems/";

    private final URI type;
    private final String title;
    private final HttpStatus status;

    // Enum constructors run once per constant at class loading.
    ProblemType(String suffix, String title, HttpStatus status) {
        this.type = URI.create(BASE_URI + suffix);
        this.title = title;
        this.status = status;
    }

    /** Creates a problem of this type; {@code detail} must be safe to show to the caller. */
    public ProblemDetail toProblem(String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        applyTo(problem);
        return problem;
    }

    /** Labels an existing problem (for example one built by Spring MVC) with this type and title. */
    void applyTo(ProblemDetail problem) {
        problem.setType(type);
        problem.setTitle(title);
    }

    /**
     * The type for problems Spring MVC raises on its own (unknown path, wrong method or media type, missing
     * parameter), so clients never see the anonymous {@code about:blank} type. Statuses that carry several meanings
     * in this API (409) are never produced by the framework and have no default.
     */
    static Optional<ProblemType> defaultForStatus(int status) {
        // Switch expression: returns a value per case; "default" covers every other status code.
        return switch (status) {
            case 400 -> Optional.of(VALIDATION_ERROR);
            case 404 -> Optional.of(NOT_FOUND);
            case 405 -> Optional.of(METHOD_NOT_ALLOWED);
            case 406 -> Optional.of(NOT_ACCEPTABLE);
            case 415 -> Optional.of(UNSUPPORTED_MEDIA_TYPE);
            case 500 -> Optional.of(INTERNAL_ERROR);
            default -> Optional.empty();
        };
    }
}
