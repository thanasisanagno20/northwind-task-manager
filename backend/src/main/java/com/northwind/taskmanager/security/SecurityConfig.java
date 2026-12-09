package com.northwind.taskmanager.security;

import com.northwind.taskmanager.user.CallerSyncFilter;
import com.northwind.taskmanager.user.UserService;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Stateless bearer-token security for the API.
 *
 * <p>Role checks live here, by method and path, rather than only in {@code @PreAuthorize}: method security runs after
 * request-body binding, so an assignee sending an invalid body to an assigner-only endpoint would get 400 instead of
 * 403 (ADR-005 amendment). The service-level annotations repeat the rules as defence in depth.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
class SecurityConfig {

    private static final String ASSIGNER = Role.ASSIGNER.name();
    private static final String ASSIGNEE = Role.ASSIGNEE.name();

    @Bean
    SecurityFilterChain apiSecurityFilterChain(HttpSecurity http,
                                               ProblemDetailAuthenticationEntryPoint authenticationEntryPoint,
                                               ProblemDetailAccessDeniedHandler accessDeniedHandler,
                                               UserService userService,
                                               @Qualifier("handlerExceptionResolver")
                                               HandlerExceptionResolver exceptionResolver) throws Exception {
        http
                // Only bearer tokens are accepted, never cookies, so there is no ambient credential to forge (CSRF).
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        // Let container error dispatches render their real status instead of a blanket 403.
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        // API description and Swagger UI are public; the API calls made from Swagger UI are not.
                        .requestMatchers(HttpMethod.GET, "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html",
                                "/swagger-ui/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/tasks").hasRole(ASSIGNER)
                        .requestMatchers(HttpMethod.PUT, "/api/tasks/*").hasRole(ASSIGNER)
                        .requestMatchers(HttpMethod.DELETE, "/api/tasks/*").hasRole(ASSIGNER)
                        .requestMatchers(HttpMethod.GET, "/api/users/assignees").hasRole(ASSIGNER)
                        .requestMatchers("/api/**").hasAnyRole(ASSIGNER, ASSIGNEE)
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                // After authorization: only callers that passed the token and role checks are mirrored locally.
                .addFilterAfter(new CallerSyncFilter(userService, exceptionResolver), AuthorizationFilter.class);
        return http.build();
    }

    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new KeycloakRealmRoleConverter());
        return converter;
    }
}
