package com.northwind.taskmanager.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class KeycloakRealmRoleConverterTest {

    private final KeycloakRealmRoleConverter converter = new KeycloakRealmRoleConverter();

    @Test
    @DisplayName("NFR-05: realm role 'assigner' becomes ROLE_ASSIGNER, unknown realm roles are dropped")
    void mapsAssignerAndDropsUnknownRoles() {
        Jwt jwt = jwtWithClaim("realm_access",
                Map.of("roles", List.of("default-roles-northwind", "assigner", "offline_access")));

        assertThat(authorities(jwt)).containsExactly("ROLE_ASSIGNER");
    }

    @Test
    @DisplayName("NFR-05: a user holding both realm roles gets both authorities")
    void mapsBothRoles() {
        Jwt jwt = jwtWithClaim("realm_access", Map.of("roles", List.of("assignee", "assigner")));

        assertThat(authorities(jwt)).containsExactlyInAnyOrder("ROLE_ASSIGNEE", "ROLE_ASSIGNER");
    }

    @Test
    @DisplayName("A-07: a token without realm_access grants no authority")
    void missingRealmAccessGrantsNothing() {
        assertThat(authorities(jwtWithClaim("scope", "openid profile"))).isEmpty();
    }

    @Test
    @DisplayName("A-07: a malformed realm_access claim grants no authority")
    void malformedRealmAccessGrantsNothing() {
        assertThat(authorities(jwtWithClaim("realm_access", Map.of("roles", "assigner")))).isEmpty();
        assertThat(authorities(jwtWithClaim("realm_access", "assigner"))).isEmpty();
    }

    private List<String> authorities(Jwt jwt) {
        Collection<GrantedAuthority> authorities = converter.convert(jwt);
        return authorities.stream().map(GrantedAuthority::getAuthority).toList();
    }

    private static Jwt jwtWithClaim(String name, Object value) {
        return Jwt.withTokenValue("token").header("alg", "RS256").subject("subject").claim(name, value).build();
    }
}
