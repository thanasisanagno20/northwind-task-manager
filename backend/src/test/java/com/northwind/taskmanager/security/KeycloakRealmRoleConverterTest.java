// Package of this file: com.northwind.taskmanager.security.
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

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-05: realm role 'assigner' becomes ROLE_ASSIGNER, unknown realm roles are dropped
    @DisplayName("NFR-05: realm role 'assigner' becomes ROLE_ASSIGNER, unknown realm roles are dropped")
    // A token with three roles: only the application role becomes an authority.
    void mapsAssignerAndDropsUnknownRoles() {
        // Build a decoded token for the test.
        Jwt jwt = jwtWithClaim("realm_access",
                Map.of("roles", List.of("default-roles-northwind", "assigner", "offline_access")));

        // Checks that authorities(jwt) is exactly "ROLE_ASSIGNER".
        assertThat(authorities(jwt)).containsExactly("ROLE_ASSIGNER");
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: NFR-05: a user holding both realm roles gets both authorities
    @DisplayName("NFR-05: a user holding both realm roles gets both authorities")
    // A user who has both roles gets both authorities.
    void mapsBothRoles() {
        // Local value jwt: jwtWithClaim("realm_access", Map.of("roles", List.of("assignee", "ass....
        Jwt jwt = jwtWithClaim("realm_access", Map.of("roles", List.of("assignee", "assigner")));

        // Checks that authorities(jwt) is, in any order, "ROLE_ASSIGNEE", "ROLE_ASSIGNER".
        assertThat(authorities(jwt)).containsExactlyInAnyOrder("ROLE_ASSIGNEE", "ROLE_ASSIGNER");
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A-07: a token without realm_access grants no authority
    @DisplayName("A-07: a token without realm_access grants no authority")
    // No realm_access claim at all means no authority (safe default).
    void missingRealmAccessGrantsNothing() {
        // Checks that authorities(jwtWithClaim("scope", "open... is empty.
        assertThat(authorities(jwtWithClaim("scope", "openid profile"))).isEmpty();
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A-07: a malformed realm_access claim grants no authority
    @DisplayName("A-07: a malformed realm_access claim grants no authority")
    // Wrong shapes (roles as a string, realm_access as a string) must not crash and must grant nothing.
    void malformedRealmAccessGrantsNothing() {
        // Checks that authorities(jwtWithClaim("realm_access"... is empty.
        assertThat(authorities(jwtWithClaim("realm_access", Map.of("roles", "assigner")))).isEmpty();
        // Checks that authorities(jwtWithClaim("realm_access"... is empty.
        assertThat(authorities(jwtWithClaim("realm_access", "assigner"))).isEmpty();
    }

    // Helper: run the converter and return the authority names as plain strings.
    private List<String> authorities(Jwt jwt) {
        // Local value authorities: converter.convert(jwt).
        Collection<GrantedAuthority> authorities = converter.convert(jwt);
        // Gives back authorities.stream().map(GrantedAuthority::getAuthority).to....
        return authorities.stream().map(GrantedAuthority::getAuthority).toList();
    }

    // Helper: build a minimal fake JWT with one claim.
    private static Jwt jwtWithClaim(String name, Object value) {
        // Gives back Jwt.withTokenValue("token").header("alg", "RS256").subject(....
        return Jwt.withTokenValue("token").header("alg", "RS256").subject("subject").claim(name, value).build();
    }
}
