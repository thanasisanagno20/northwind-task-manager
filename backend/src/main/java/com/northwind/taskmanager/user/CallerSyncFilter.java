package com.northwind.taskmanager.user;

import com.northwind.taskmanager.security.Caller;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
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

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken token) {
            try {
                userService.recordCaller(Caller.from(token));
            } catch (RuntimeException e) {
                exceptionResolver.resolveException(request, response, null, e);
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
