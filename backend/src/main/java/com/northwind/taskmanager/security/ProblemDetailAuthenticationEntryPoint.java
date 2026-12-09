package com.northwind.taskmanager.security;

import com.northwind.taskmanager.common.error.ProblemType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Answers missing, malformed, expired or otherwise invalid tokens with 401 and a problem+json body.
 *
 * <p>Delegates to Spring's bearer entry point first so the RFC 6750 {@code WWW-Authenticate: Bearer} header (with
 * {@code error="invalid_token"} where applicable) is kept; the body never echoes token contents.
 */
@Component
class ProblemDetailAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final BearerTokenAuthenticationEntryPoint bearerEntryPoint = new BearerTokenAuthenticationEntryPoint();
    private final ProblemDetailResponseWriter writer;

    ProblemDetailAuthenticationEntryPoint(ProblemDetailResponseWriter writer) {
        this.writer = writer;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        bearerEntryPoint.commence(request, response, authException);
        writer.write(request, response,
                ProblemType.UNAUTHENTICATED.toProblem("A valid bearer token is required to access this resource."));
    }
}
