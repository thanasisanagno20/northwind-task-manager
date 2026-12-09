package com.northwind.taskmanager.security;

import com.northwind.taskmanager.common.error.ProblemType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
// The exception that means "authenticated, but not allowed".
import org.springframework.security.access.AccessDeniedException;
// Spring Security's extension point for answering 403.
import org.springframework.security.web.access.AccessDeniedHandler;
// Registers this class as a bean that Spring finds by scanning.
import org.springframework.stereotype.Component;

import java.io.IOException;

/** Answers authenticated callers whose role does not allow the operation with 403 and a problem+json body. */
@Component
class ProblemDetailAccessDeniedHandler implements AccessDeniedHandler {

    // Helper that serialises the problem as JSON (see ProblemDetailResponseWriter).
    private final ProblemDetailResponseWriter writer;

    // Constructor injection: Spring passes the writer in; the field can be final, which makes the class easy to test.
    ProblemDetailAccessDeniedHandler(ProblemDetailResponseWriter writer) {
        this.writer = writer;
    }

    // Spring Security calls this whenever a role check fails.
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        // The message is fixed text: the real exception message is not shown to the client (no internals leak).
        writer.write(request, response,
                ProblemType.FORBIDDEN.toProblem("Your role does not allow this operation."));
    }
}
