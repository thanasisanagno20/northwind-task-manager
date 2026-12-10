// Package of this file: com.northwind.taskmanager.security.
package com.northwind.taskmanager.security;

// Our own class ProblemType (package common.error).
import com.northwind.taskmanager.common.error.ProblemType;
// Servlet: the incoming HTTP request.
import jakarta.servlet.http.HttpServletRequest;
// Servlet: the outgoing HTTP response.
import jakarta.servlet.http.HttpServletResponse;
// Base class of "login failed / token invalid" exceptions.
import org.springframework.security.core.AuthenticationException;
// Spring's standard 401 handler for bearer tokens; it sets the WWW-Authenticate header.
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
// Interface for "what to do when an unauthenticated request hits a protected URL".
import org.springframework.security.web.AuthenticationEntryPoint;
// Spring: generic managed bean.
import org.springframework.stereotype.Component;

// JDK: input/output failure.
import java.io.IOException;

/**
 * Answers missing, malformed, expired or otherwise invalid tokens with 401 and a problem+json body.
 *
 * <p>Delegates to Spring's bearer entry point first so the RFC 6750 {@code WWW-Authenticate: Bearer} header (with
 * {@code error="invalid_token"} where applicable) is kept; the body never echoes token contents.
 */
@Component
// Declares the class ProblemDetailAuthenticationEntryPoint (it implements/extends: AuthenticationEntryPoint).
class ProblemDetailAuthenticationEntryPoint implements AuthenticationEntryPoint {

    // Spring's own handler, reused for the header part of the answer.
    private final BearerTokenAuthenticationEntryPoint bearerEntryPoint = new BearerTokenAuthenticationEntryPoint();
    // Writes the JSON body.
    private final ProblemDetailResponseWriter writer;

    // Constructor of ProblemDetailAuthenticationEntryPoint: Spring (or the caller) passes the dependencies in here.
    ProblemDetailAuthenticationEntryPoint(ProblemDetailResponseWriter writer) {
        // Stores writer in the field writer.
        this.writer = writer;
    }

    // Called when a request has no token, or a token that failed validation.
    @Override
    // Called when no valid token is present: answers 401 as problem+json.
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        // First let Spring set status 401 and the WWW-Authenticate header (clients rely on it)...
        bearerEntryPoint.commence(request, response, authException);
        // ...then write our JSON body. The text is generic so it never reveals why the token was rejected.
        writer.write(request, response,
                ProblemType.UNAUTHENTICATED.toProblem("A valid bearer token is required to access this resource."));
    }
}
