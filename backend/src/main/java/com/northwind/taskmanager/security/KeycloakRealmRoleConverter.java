// Package of this file: com.northwind.taskmanager.security.
package com.northwind.taskmanager.security;

// Generic "turn an A into a B" interface from Spring.
import org.springframework.core.convert.converter.Converter;
// A permission string held by the logged-in user (here: ROLE_ASSIGNER / ROLE_ASSIGNEE).
import org.springframework.security.core.GrantedAuthority;
// The simplest GrantedAuthority implementation: it just wraps a string.
import org.springframework.security.core.authority.SimpleGrantedAuthority;
// The verified token with its claims.
import org.springframework.security.oauth2.jwt.Jwt;

// JDK: general group of elements.
import java.util.Collection;
// JDK: ordered collection.
import java.util.List;
// JDK: key to value collection.
import java.util.Map;

/**
 * Maps Keycloak realm roles ({@code realm_access.roles}) to {@code ROLE_ASSIGNER} / {@code ROLE_ASSIGNEE}.
 *
 * <p>Spring's default converter reads only the flat {@code scope} claim, while Keycloak nests realm roles. Roles the
 * application does not know (such as {@code default-roles-northwind}) are dropped so they can never satisfy a rule.
 */
public class KeycloakRealmRoleConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    // Keycloak puts realm roles at: { "realm_access": { "roles": ["assigner", ...] } }
    private static final String REALM_ACCESS_CLAIM = "realm_access";
    // Constant ROLES_KEY = "roles".
    private static final String ROLES_KEY = "roles";

    // Called once per request with the already-verified token; returns the permissions of that user.
    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        // Defensive reading: the claim might be missing or have an unexpected shape. "instanceof Map<?,?> realmAccess"
        // checks the type and gives us a typed variable in one step. If either level is not what we expect,
        // the user simply gets no roles (and every protected rule then denies them).
        if (!(jwt.getClaims().get(REALM_ACCESS_CLAIM) instanceof Map<?, ?> realmAccess)
                || !(realmAccess.get(ROLES_KEY) instanceof Collection<?> realmRoles)) {
            // Gives back List.of().
            return List.of();
        }
        // Turn each role name into a Spring authority such as ROLE_ASSIGNER.
        return realmRoles.stream()
                // Ignore anything in the list that is not a string.
                .filter(String.class::isInstance)
                .map(String.class::cast)
                // Keep only roles we know; unknown roles become an empty Optional and disappear in flatMap.
                .flatMap(realmRole -> Role.fromRealmRole(realmRole).stream())
                // A role listed twice must count once.
                .distinct()
                // Wrap each known role as "ROLE_ASSIGNER"-style authority ("<GrantedAuthority>" fixes the stream's type).
                .<GrantedAuthority>map(role -> new SimpleGrantedAuthority(role.authority()))
                .toList();
    }
}
