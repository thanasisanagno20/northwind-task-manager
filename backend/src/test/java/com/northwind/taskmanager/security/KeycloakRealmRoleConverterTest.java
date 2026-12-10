package com.northwind.taskmanager.security;

// Imports: JUnit, Spring Security's authority and JWT types, and collections.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// Spring Security: one permission or role of the caller.
import org.springframework.security.core.GrantedAuthority;
// Spring Security: a decoded and verified token.
import org.springframework.security.oauth2.jwt.Jwt;

// JDK: general group of elements.
import java.util.Collection;
// JDK: ordered collection.
import java.util.List;
// JDK: key to value collection.
import java.util.Map;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;

// Unit tests for the class that turns Keycloak realm roles into Spring authorities. No Spring context needed.
class KeycloakRealmRoleConverterTest {

    // The class under test.
    private final KeycloakRealmRoleConverter converter = new KeycloakRealmRoleConverter();

    @Test
    @DisplayName("NFR-05: realm role 'assigner' becomes ROLE_ASSIGNER, unknown realm roles are dropped")
    // A token with three roles: only the application role becomes an authority.
    void mapsAssignerAndDropsUnknownRoles() {
        Jwt jwt = jwtWithClaim("realm_access",
                Map.of("roles", List.of("default-roles-northwind", "assigner", "offline_access")));

        assertThat(authorities(jwt)).containsExactly("ROLE_ASSIGNER");
    }

    @Test
    @DisplayName("NFR-05: a user holding both realm roles gets both authorities")
    // A user who has both roles gets both authorities.
    void mapsBothRoles() {
        Jwt jwt = jwtWithClaim("realm_access", Map.of("roles", List.of("assignee", "assigner")));

        assertThat(authorities(jwt)).containsExactlyInAnyOrder("ROLE_ASSIGNEE", "ROLE_ASSIGNER");
    }

    @Test
    @DisplayName("A-07: a token without realm_access grants no authority")
    // No realm_access claim at all means no authority (safe default).
    void missingRealmAccessGrantsNothing() {
        assertThat(authorities(jwtWithClaim("scope", "openid profile"))).isEmpty();
    }

    @Test
    @DisplayName("A-07: a malformed realm_access claim grants no authority")
    // Wrong shapes (roles as a string, realm_access as a string) must not crash and must grant nothing.
    void malformedRealmAccessGrantsNothing() {
        assertThat(authorities(jwtWithClaim("realm_access", Map.of("roles", "assigner")))).isEmpty();
        assertThat(authorities(jwtWithClaim("realm_access", "assigner"))).isEmpty();
    }

    // Helper: run the converter and return the authority names as plain strings.
    private List<String> authorities(Jwt jwt) {
        Collection<GrantedAuthority> authorities = converter.convert(jwt);
        return authorities.stream().map(GrantedAuthority::getAuthority).toList();
    }

    // Helper: build a minimal fake JWT with one claim.
    private static Jwt jwtWithClaim(String name, Object value) {
        return Jwt.withTokenValue("token").header("alg", "RS256").subject("subject").claim(name, value).build();
    }
}
