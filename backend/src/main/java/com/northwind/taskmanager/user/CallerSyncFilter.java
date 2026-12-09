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

import java.io.IOException;

/**
 * Upserts the caller into {@code app_user} on every API request.
 *
 * <p>Registered in the security filter chain after the authorization filter, so only callers who passed both the
 * token and the role check are written; a user without an application role never reaches the database.
 */
public class CallerSyncFilter extends OncePerRequestFilter {

    private final UserService userService;

    public CallerSyncFilter(UserService userService) {
        this.userService = userService;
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
            userService.recordCaller(Caller.from(token));
        }
        chain.doFilter(request, response);
    }
}
