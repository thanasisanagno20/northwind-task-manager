package com.northwind.taskmanager.security;

// Imports: JUnit, Spring Security token classes, AssertJ.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// Spring Security: caller is authenticated but not allowed (403).
import org.springframework.security.access.AccessDeniedException;
// Spring Security: helpers to build authority lists.
import org.springframework.security.core.authority.AuthorityUtils;
// Spring Security: a decoded and verified token.
import org.springframework.security.oauth2.jwt.Jwt;
// Spring Security: the authenticated caller built from a Jwt.
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;
// AssertJ: asserts the thrown exception.
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Unit tests for Caller.from(): how identity and role are read from a validated token.
class CallerTest {

    // The user id (the token's "sub" claim) used in all tests.
    private static final String SUBJECT = "a11ce000-0000-4000-8000-000000000001";

    @Test
    @DisplayName("A-06: id, username and full name come from sub, preferred_username and name")
    // id/username/name come from the matching claims; ROLE_ASSIGNER becomes Role.ASSIGNER.
    void readsIdentityFromClaims() {
        Caller caller = Caller.from(token(jwt("alice", "Alice Anderson"), "ROLE_ASSIGNER"));

        assertThat(caller).isEqualTo(new Caller(UUID.fromString(SUBJECT), "alice", "Alice Anderson", Role.ASSIGNER));
    }

    @Test
    @DisplayName("A-07: a user with both roles acts as assigner")
    // If someone has both roles, the stronger one wins.
    void bothRolesActAsAssigner() {
        Caller caller = Caller.from(token(jwt("alice", "Alice Anderson"), "ROLE_ASSIGNEE", "ROLE_ASSIGNER"));

        assertThat(caller.role()).isEqualTo(Role.ASSIGNER);
    }

    @Test
    @DisplayName("A-07: a user with neither role is refused")
    // No application role at all: access is denied.
    void noRoleIsRefused() {
        assertThatThrownBy(() -> Caller.from(token(jwt("nora", "Nora"))))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Full name falls back to the username when the profile has no name")
    // A token without a name claim still works: the username is shown instead.
    void fullNameFallsBackToUsername() {
        Caller caller = Caller.from(token(jwt("bob", null), "ROLE_ASSIGNEE"));

        assertThat(caller.fullName()).isEqualTo("bob");
    }

    // Helper: a fake token; the name claim is added only when given.
    private static Jwt jwt(String username, String name) {
        Jwt.Builder builder = Jwt.withTokenValue("token").header("alg", "RS256").subject(SUBJECT)
                .claim("preferred_username", username);
        if (name != null) {
            builder.claim("name", name);
        }
        return builder.build();
    }

    // Helper: wraps the token with the given authorities, like Spring does after validation.
    private static JwtAuthenticationToken token(Jwt jwt, String... authorities) {
        return new JwtAuthenticationToken(jwt, AuthorityUtils.createAuthorityList(authorities));
    }
}
