// Package of this file: com.northwind.taskmanager.security.
package com.northwind.taskmanager.security;

// Jackson's JSON serialiser.
import com.fasterxml.jackson.databind.ObjectMapper;
// Servlet: the incoming HTTP request.
import jakarta.servlet.http.HttpServletRequest;
// Servlet: the outgoing HTTP response.
import jakarta.servlet.http.HttpServletResponse;
// OpenAPI or Spring: a content type such as application/json (see usage).
import org.springframework.http.MediaType;
// RFC 9457 "problem details" object: type, title, status, detail, instance.
import org.springframework.http.ProblemDetail;
// Spring: generic managed bean.
import org.springframework.stereotype.Component;

// JDK: input/output failure.
import java.io.IOException;
// JDK: a web address.
import java.net.URI;

/**
 * Writes a {@link ProblemDetail} from inside the security filter chain. 401 and 403 are produced before Spring MVC
 * runs, so the {@code @RestControllerAdvice} cannot render them; this keeps their body shape identical anyway.
 */
@Component
// Declares the class ProblemDetailResponseWriter.
class ProblemDetailResponseWriter {

    // Spring's configured JSON mapper (same settings as the rest of the API).
    private final ObjectMapper objectMapper;

    // Constructor of ProblemDetailResponseWriter: Spring (or the caller) passes the dependencies in here.
    ProblemDetailResponseWriter(ObjectMapper objectMapper) {
        // Stores objectMapper in the field objectMapper.
        this.objectMapper = objectMapper;
    }

    // Method (returns nothing): write.
    void write(HttpServletRequest request, HttpServletResponse response, ProblemDetail problem) throws IOException {
        // "instance" tells the client which request path caused the problem (query string is not included).
        problem.setInstance(URI.create(request.getRequestURI()));
        // HTTP status line, taken from the problem so both always agree.
        response.setStatus(problem.getStatus());
        // The registered media type for problem details: application/problem+json.
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        // Write the JSON straight to the response body.
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
