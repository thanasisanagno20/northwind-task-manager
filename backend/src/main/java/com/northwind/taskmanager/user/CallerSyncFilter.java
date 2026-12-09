package com.northwind.taskmanager.user;

import com.northwind.taskmanager.security.Caller;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
// Base class that guarantees the filter runs only once per request.
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;

/**
 * Mirrors the caller into {@code app_user} on every API request (cheap: a write happens only on change).
 *
 * <p>Registered in the security filter chain after the authorization filter, so only callers who passed both the
 * token and the role check are written; a user without an application role never reaches the database.
 */
public class CallerSyncFilter extends OncePerRequestFilter {

    private final UserService userService;
    private final HandlerExceptionResolver exceptionResolver;

    /**
     * @param exceptionResolver Spring MVC's resolver; failures here happen before the DispatcherServlet, so they are
     *                          passed to it explicitly to get the same problem+json body as any controller error
     */
    public CallerSyncFilter(UserService userService, HandlerExceptionResolver exceptionResolver) {
        this.userService = userService;
        this.exceptionResolver = exceptionResolver;
    }

    // Skip everything that is not an API call (health check, Swagger pages): they carry no user to record.
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    // The actual work for each API request.
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // The authentication the security filters placed for this request.
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        // Only JWT-authenticated callers are recorded.
        if (authentication instanceof JwtAuthenticationToken token) {
            try {
                // Create/refresh the local copy of the user.
                userService.recordCaller(Caller.from(token));
            } catch (RuntimeException e) {
                // A failure here (for example the database is down) happens before Spring MVC; hand it to MVC's
                // resolver so the client still gets the normal JSON error format, then stop the chain.
                exceptionResolver.resolveException(request, response, null, e);
                return;
            }
        }
        // Continue with the rest of the filters and finally the controller.
        chain.doFilter(request, response);
    }
}
