package com.northwind.taskmanager.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Maps Keycloak realm roles ({@code realm_access.roles}) to {@code ROLE_ASSIGNER} / {@code ROLE_ASSIGNEE}.
 *
 * <p>Spring's default converter reads only the flat {@code scope} claim, while Keycloak nests realm roles. Roles the
 * application does not know (such as {@code default-roles-northwind}) are dropped so they can never satisfy a rule.
 */
public class KeycloakRealmRoleConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    private static final String REALM_ACCESS_CLAIM = "realm_access";
    private static final String ROLES_KEY = "roles";

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        if (!(jwt.getClaims().get(REALM_ACCESS_CLAIM) instanceof Map<?, ?> realmAccess)
                || !(realmAccess.get(ROLES_KEY) instanceof Collection<?> realmRoles)) {
            return List.of();
        }
        return realmRoles.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .flatMap(realmRole -> Role.fromRealmRole(realmRole).stream())
                .distinct()
                .<GrantedAuthority>map(role -> new SimpleGrantedAuthority(role.authority()))
                .toList();
    }
}
