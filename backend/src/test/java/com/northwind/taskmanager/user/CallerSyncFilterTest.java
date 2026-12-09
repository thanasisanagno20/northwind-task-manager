package com.northwind.taskmanager.user;

// Imports: JUnit, Spring's mock servlet objects, security classes and Mockito helpers.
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

// A plain unit test (no Spring context, no database): the filter and its collaborators are created by hand.
class CallerSyncFilterTest {

    // Mocks: fake versions that do nothing unless told to. The filter is the real class under test.
    private final UserService userService = mock(UserService.class);
    private final HandlerExceptionResolver resolver = mock(HandlerExceptionResolver.class);
    private final CallerSyncFilter filter = new CallerSyncFilter(userService, resolver);

    // Runs after each test: the security context is global state, so it is cleared to avoid leaking into other tests.
    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    // The requirement: when saving the caller fails, the error must go through the normal error handling (so the client gets a clean problem+json), not escape as a raw exception.
    @Test
    @DisplayName("NFR-11: a database failure while recording the caller is rendered by the MVC exception advice")
    void failureIsDelegatedToExceptionResolver() throws Exception {
        // Arrange: a signed-in user (a fake JWT for Bob with the assignee role).
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "RS256")
                .subject("b0b00000-0000-4000-8000-000000000002").claim("preferred_username", "bob").build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, AuthorityUtils.createAuthorityList("ROLE_ASSIGNEE")));
        // Make the user service fail as if the database were down.
        DataAccessResourceFailureException failure = new DataAccessResourceFailureException("database down");
        doThrow(failure).when(userService).recordCaller(any());
        // Fake request/response/filter chain objects.
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/tasks");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        // Act: run the filter.
        filter.doFilter(request, response, chain);

        // The failure was handed to the exception resolver...
        verify(resolver).resolveException(same(request), same(response), isNull(), same(failure));
        // ...and the request was stopped before reaching any controller.
        assertThat(chain.getRequest()).as("request must not reach the controller").isNull();
    }
}
