// Package of this file: com.northwind.taskmanager.security.
package com.northwind.taskmanager.security;

// Our own filter that mirrors the logged-in Keycloak user into the local database.
import com.northwind.taskmanager.user.CallerSyncFilter;
// Service that does the actual "create or update the local user" work for that filter.
import com.northwind.taskmanager.user.UserService;
// Tells apart normal requests from the servlet container's internal "error page" dispatch.
import jakarta.servlet.DispatcherType;
// Lets us pick one specific bean when several beans have the same type.
import org.springframework.beans.factory.annotation.Qualifier;
// @Bean marks a method whose return value Spring manages (creates once and injects where needed).
import org.springframework.context.annotation.Bean;
// @Configuration marks a class that declares beans.
import org.springframework.context.annotation.Configuration;
// Enum of HTTP verbs (GET, POST, ...), used to write rules per verb.
import org.springframework.http.HttpMethod;
// Turns on @PreAuthorize/@PostAuthorize checks on methods.
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
// The builder used to describe the whole security setup of the web layer.
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
// Helper that lets us write "disable" as a method reference.
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
// Says whether the server may keep a session between requests (we say: never).
import org.springframework.security.config.http.SessionCreationPolicy;
// Converts a validated JWT into a Spring Security "Authentication" object.
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
// The finished chain of security filters that every request passes through.
import org.springframework.security.web.SecurityFilterChain;
// The filter that applies the "who may call what" rules; our sync filter runs right after it.
import org.springframework.security.web.access.intercept.AuthorizationFilter;
// Turns an exception thrown inside a filter into a normal error response (handled by our global handler).
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Stateless bearer-token security for the API.
 *
 * <p>Role checks live here, by method and path, rather than only in {@code @PreAuthorize}: method security runs after
 * request-body binding, so an assignee sending an invalid body to an assigner-only endpoint would get 400 instead of
 * 403 (ADR-005 amendment). The service-level annotations repeat the rules as defence in depth.
 */
// Marks this class as a source of beans. proxyBeanMethods=false skips an unneeded proxy, so startup is a bit faster.
@Configuration(proxyBeanMethods = false)
// Switches on annotation-based checks (@PreAuthorize) used in the service layer as a second line of defence.
@EnableMethodSecurity
// Declares the class SecurityConfig.
class SecurityConfig {

    // Role names as plain strings ("ASSIGNER"); hasRole() adds the "ROLE_" prefix itself.
    private static final String ASSIGNER = Role.ASSIGNER.name();
    // Constant ASSIGNEE = Role.ASSIGNEE.name().
    private static final String ASSIGNEE = Role.ASSIGNEE.name();

    // Spring calls this method once at startup and uses the returned chain for every HTTP request.
    @Bean
    // Defines the rules every request goes through.
    SecurityFilterChain apiSecurityFilterChain(HttpSecurity http,
                                               // Writes a 401 answer as JSON (RFC 9457) when the token is missing or bad.
                                               ProblemDetailAuthenticationEntryPoint authenticationEntryPoint,
                                               // Writes a 403 answer as JSON when the role is not allowed.
                                               ProblemDetailAccessDeniedHandler accessDeniedHandler,
                                               // Used by the sync filter to store the caller locally.
                                               UserService userService,
                                               // Several resolvers exist; this name picks the standard one.
                                               @Qualifier("handlerExceptionResolver")
                                               // The resolver lets filters report errors in the same JSON format.
                                               HandlerExceptionResolver exceptionResolver) throws Exception {
        // Start of the fluent configuration of the security rules (details follow).
        http
                // Only bearer tokens are accepted, never cookies, so there is no ambient credential to forge (CSRF).
                // CSRF protection is therefore switched off: it only matters when the browser attaches credentials itself.
                .csrf(AbstractHttpConfigurer::disable)
                // STATELESS: the server never creates an HTTP session; every request must carry its own token.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Rules are checked top to bottom and the first match wins, so specific rules must come first.
                .authorizeHttpRequests(requests -> requests
                        // Let container error dispatches render their real status instead of a blanket 403.
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // Docker's health check calls this without a token, so it is public (and only GET).
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        // API description and Swagger UI are public; the API calls made from Swagger UI are not.
                        .requestMatchers(HttpMethod.GET, "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html",
                                "/swagger-ui/**").permitAll()
                        // Only an assigner may create a task...
                        .requestMatchers(HttpMethod.POST, "/api/tasks").hasRole(ASSIGNER)
                        // ...edit a task (the "*" matches exactly one path segment, the task id)...
                        .requestMatchers(HttpMethod.PUT, "/api/tasks/*").hasRole(ASSIGNER)
                        // ...delete a task...
                        .requestMatchers(HttpMethod.DELETE, "/api/tasks/*").hasRole(ASSIGNER)
                        // ...and see the list of people a task can be assigned to.
                        .requestMatchers(HttpMethod.GET, "/api/users/assignees").hasRole(ASSIGNER)
                        // Everything else under /api needs either role (ownership is checked later, in the service).
                        .requestMatchers("/api/**").hasAnyRole(ASSIGNER, ASSIGNEE)
                        // Fail closed: any path not listed above is refused, so a forgotten route is never open.
                        .anyRequest().denyAll())
                // Turn this application into an OAuth2 "resource server": it accepts and validates JWT access tokens.
                .oauth2ResourceServer(resourceServer -> resourceServer
                        // Validate the token as a JWT and translate Keycloak's roles into Spring authorities.
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        // Missing/invalid token -> our JSON 401.
                        .authenticationEntryPoint(authenticationEntryPoint)
                        // Valid token but wrong role -> our JSON 403.
                        .accessDeniedHandler(accessDeniedHandler))
                // Same two handlers for errors raised outside the bearer-token filter.
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                // After authorization: only callers that passed the token and role checks are mirrored locally.
                .addFilterAfter(new CallerSyncFilter(userService, exceptionResolver), AuthorizationFilter.class);
        // Freeze the description above into the actual filter chain.
        return http.build();
    }

    // Builds the converter that reads Keycloak's nested "realm_access.roles" claim (see KeycloakRealmRoleConverter).
    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        // Local value converter: new JwtAuthenticationConverter().
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        // Replace Spring's default scope-based authorities with our realm-role based ones.
        converter.setJwtGrantedAuthoritiesConverter(new KeycloakRealmRoleConverter());
        // Gives the value of converter back to the caller.
        return converter;
    }
}
