package com.northwind.taskmanager.user;

// Imports: JUnit, Spring's mock servlet objects, security classes and Mockito helpers.
import org.junit.jupiter.api.AfterEach;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// Spring: database is unreachable.
import org.springframework.dao.DataAccessResourceFailureException;
// Spring test: fake filter chain.
import org.springframework.mock.web.MockFilterChain;
// Spring test: fake HTTP request.
import org.springframework.mock.web.MockHttpServletRequest;
// Spring test: fake HTTP response.
import org.springframework.mock.web.MockHttpServletResponse;
// Spring Security: helpers to build authority lists.
import org.springframework.security.core.authority.AuthorityUtils;
// Spring Security: holds the current caller for this request.
import org.springframework.security.core.context.SecurityContextHolder;
// Spring Security: a decoded and verified token.
import org.springframework.security.oauth2.jwt.Jwt;
// Spring Security: the authenticated caller built from a Jwt.
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
// Spring MVC: turns exceptions into responses, also from filters.
import org.springframework.web.servlet.HandlerExceptionResolver;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;
// Mockito: matches any argument.
import static org.mockito.ArgumentMatchers.any;
// Mockito: matches a null argument.
import static org.mockito.ArgumentMatchers.isNull;
// Mockito: matches the same instance.
import static org.mockito.ArgumentMatchers.same;
// Mockito: make a mock throw.
import static org.mockito.Mockito.doThrow;
// Mockito: create a fake object.
import static org.mockito.Mockito.mock;
// Mockito: check that a call happened.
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
