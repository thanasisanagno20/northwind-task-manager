package com.northwind.taskmanager.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The authenticated user of the current request, as seen by the services.
 *
 * @param id       Keycloak {@code sub}; the stable key for users (usernames can be reused)
 * @param username {@code preferred_username}
 * @param fullName {@code name}, falling back to the username when the profile has no name
 * @param role     the effective application role
 */
public record Caller(UUID id, String username, String fullName, Role role) {

    /**
     * Builds the caller from a validated token. A user holding both realm roles acts as assigner (A-07); a user with
     * neither is rejected, although the filter chain already stops such users before any controller runs.
     */
    public static Caller from(JwtAuthenticationToken authentication) {
        Jwt jwt = authentication.getToken();
        String username = firstNonBlank(jwt.getClaimAsString("preferred_username"), jwt.getSubject());
        String fullName = firstNonBlank(jwt.getClaimAsString("name"), username);
        return new Caller(UUID.fromString(jwt.getSubject()), username, fullName,
                effectiveRole(authentication.getAuthorities()));
    }

    public boolean isAssigner() {
        return role == Role.ASSIGNER;
    }

    private static Role effectiveRole(Collection<GrantedAuthority> authorities) {
        Set<String> granted = authorities.stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
        if (granted.contains(Role.ASSIGNER.authority())) {
            return Role.ASSIGNER;
        }
        if (granted.contains(Role.ASSIGNEE.authority())) {
            return Role.ASSIGNEE;
        }
        throw new AccessDeniedException("The caller has no application role");
    }

    private static String firstNonBlank(String preferred, String fallback) {
        return preferred == null || preferred.isBlank() ? fallback : preferred;
    }
}
