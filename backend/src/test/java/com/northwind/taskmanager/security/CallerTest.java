package com.northwind.taskmanager.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CallerTest {

    private static final String SUBJECT = "a11ce000-0000-4000-8000-000000000001";

    @Test
    @DisplayName("A-06: id, username and full name come from sub, preferred_username and name")
    void readsIdentityFromClaims() {
        Caller caller = Caller.from(token(jwt("alice", "Alice Anderson"), "ROLE_ASSIGNER"));

        assertThat(caller).isEqualTo(new Caller(UUID.fromString(SUBJECT), "alice", "Alice Anderson", Role.ASSIGNER));
    }

    @Test
    @DisplayName("A-07: a user with both roles acts as assigner")
    void bothRolesActAsAssigner() {
        Caller caller = Caller.from(token(jwt("alice", "Alice Anderson"), "ROLE_ASSIGNEE", "ROLE_ASSIGNER"));

        assertThat(caller.role()).isEqualTo(Role.ASSIGNER);
    }

    @Test
    @DisplayName("A-07: a user with neither role is refused")
    void noRoleIsRefused() {
        assertThatThrownBy(() -> Caller.from(token(jwt("nora", "Nora"))))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Full name falls back to the username when the profile has no name")
    void fullNameFallsBackToUsername() {
        Caller caller = Caller.from(token(jwt("bob", null), "ROLE_ASSIGNEE"));

        assertThat(caller.fullName()).isEqualTo("bob");
    }

    private static Jwt jwt(String username, String name) {
        Jwt.Builder builder = Jwt.withTokenValue("token").header("alg", "RS256").subject(SUBJECT)
                .claim("preferred_username", username);
        if (name != null) {
            builder.claim("name", name);
        }
        return builder.build();
    }

    private static JwtAuthenticationToken token(Jwt jwt, String... authorities) {
        return new JwtAuthenticationToken(jwt, AuthorityUtils.createAuthorityList(authorities));
    }
}
