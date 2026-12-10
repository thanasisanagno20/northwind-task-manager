// Package of this file: com.northwind.taskmanager.user.
package com.northwind.taskmanager.user;

// Our own class Caller (package security).
import com.northwind.taskmanager.security.Caller;
// Servlet: the remaining filters after this one.
import jakarta.servlet.FilterChain;
// Servlet: error type thrown by filters.
import jakarta.servlet.ServletException;
// Servlet: the incoming HTTP request.
import jakarta.servlet.http.HttpServletRequest;
// Servlet: the outgoing HTTP response.
import jakarta.servlet.http.HttpServletResponse;
// Spring Security: who the caller is.
import org.springframework.security.core.Authentication;
// Spring Security: holds the current caller for this request.
import org.springframework.security.core.context.SecurityContextHolder;
// Spring Security: the authenticated caller built from a Jwt.
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
// Base class that guarantees the filter runs only once per request.
import org.springframework.web.filter.OncePerRequestFilter;
// Spring MVC: turns exceptions into responses, also from filters.
import org.springframework.web.servlet.HandlerExceptionResolver;

// JDK: input/output failure.
import java.io.IOException;

/**
 * Mirrors the caller into {@code app_user} on every API request (cheap: a write happens only on change).
 *
 * <p>Registered in the security filter chain after the authorization filter, so only callers who passed both the
 * token and the role check are written; a user without an application role never reaches the database.
 */
public class CallerSyncFilter extends OncePerRequestFilter {

    // Field userService of type UserService.
    private final UserService userService;
    // Field exceptionResolver of type HandlerExceptionResolver.
    private final HandlerExceptionResolver exceptionResolver;

    /**
     * @param exceptionResolver Spring MVC's resolver; failures here happen before the DispatcherServlet, so they are
     *                          passed to it explicitly to get the same problem+json body as any controller error
     */
    public CallerSyncFilter(UserService userService, HandlerExceptionResolver exceptionResolver) {
        // Stores userService in the field userService.
        this.userService = userService;
        // Stores exceptionResolver in the field exceptionResolver.
        this.exceptionResolver = exceptionResolver;
    }

    // Skip everything that is not an API call (health check, Swagger pages): they carry no user to record.
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // Gives back !request.getRequestURI().startsWith("/api/").
        return !request.getRequestURI().startsWith("/api/");
    }

    // The actual work for each API request.
    @Override
    // Runs once per request, after authentication.
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // The authentication the security filters placed for this request.
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        // Only JWT-authenticated callers are recorded.
        if (authentication instanceof JwtAuthenticationToken token) {
            // Start of a block where an error is expected and handled.
            try {
                // Create/refresh the local copy of the user.
                userService.recordCaller(Caller.from(token));
            // Handles that error here.
            } catch (RuntimeException e) {
                // A failure here (for example the database is down) happens before Spring MVC; hand it to MVC's
                // resolver so the client still gets the normal JSON error format, then stop the chain.
                exceptionResolver.resolveException(request, response, null, e);
                // Nothing more to do here (the request already continued).
                return;
            }
        }
        // Continue with the rest of the filters and finally the controller.
        chain.doFilter(request, response);
    }
}
