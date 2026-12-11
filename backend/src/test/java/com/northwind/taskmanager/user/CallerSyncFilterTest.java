package com.northwind.taskmanager.user;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.servlet.HandlerExceptionResolver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class CallerSyncFilterTest {

    private final UserService userService = mock(UserService.class);
    private final HandlerExceptionResolver resolver = mock(HandlerExceptionResolver.class);
    private final CallerSyncFilter filter = new CallerSyncFilter(userService, resolver);

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("NFR-11: a database failure while recording the caller is rendered by the MVC exception advice")
    void failureIsDelegatedToExceptionResolver() throws Exception {
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "RS256")
                .subject("b0b00000-0000-4000-8000-000000000002").claim("preferred_username", "bob").build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, AuthorityUtils.createAuthorityList("ROLE_ASSIGNEE")));
        DataAccessResourceFailureException failure = new DataAccessResourceFailureException("database down");
        doThrow(failure).when(userService).recordCaller(any());
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/tasks");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        verify(resolver).resolveException(same(request), same(response), isNull(), same(failure));
        assertThat(chain.getRequest()).as("request must not reach the controller").isNull();
    }
}
