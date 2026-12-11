// Package of this file: com.northwind.taskmanager.security.
package com.northwind.taskmanager.security;

// Our own class ProblemType (package common.error).
import com.northwind.taskmanager.common.error.ProblemType;
// Servlet: the incoming HTTP request.
import jakarta.servlet.http.HttpServletRequest;
// Servlet: the outgoing HTTP response.
import jakarta.servlet.http.HttpServletResponse;
// The exception that means "authenticated, but not allowed".
import org.springframework.security.access.AccessDeniedException;
// Spring Security's extension point for answering 403.
import org.springframework.security.web.access.AccessDeniedHandler;
// Registers this class as a bean that Spring finds by scanning.
import org.springframework.stereotype.Component;

// JDK: input/output failure.
import java.io.IOException;

/** Answers authenticated callers whose role does not allow the operation with 403 and a problem+json body. */
@Component
// Declares the class ProblemDetailAccessDeniedHandler (it implements/extends: AccessDeniedHandler).
class ProblemDetailAccessDeniedHandler implements AccessDeniedHandler {

    // Helper that serialises the problem as JSON (see ProblemDetailResponseWriter).
    private final ProblemDetailResponseWriter writer;

    // Constructor injection: Spring passes the writer in; the field can be final, which makes the class easy to test.
    ProblemDetailAccessDeniedHandler(ProblemDetailResponseWriter writer) {
        // Stores writer in the field writer.
        this.writer = writer;
    }

    // Spring Security calls this whenever a role check fails.
    @Override
    // Called when an authenticated caller is not allowed: answers 403 as problem+json.
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        // The message is fixed text: the real exception message is not shown to the client (no internals leak).
        writer.write(request, response,
                ProblemType.FORBIDDEN.toProblem("Your role does not allow this operation."));
    }
}
