package com.northwind.taskmanager.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Access to the Keycloak Admin API through the backend's service account (client credentials).
 *
 * @param adminBaseUrl      Keycloak base URL reachable from the backend (inside compose: {@code http://keycloak:8080})
 * @param realm             realm whose users are listed
 * @param clientId          confidential client with the {@code view-users} service-account role
 * @param clientSecret      that client's secret
 * @param assigneeCacheTtl  how long the assignee list is reused before Keycloak is asked again
 */
@Validated
@ConfigurationProperties("app.keycloak")
public record KeycloakAdminProperties(
        @NotBlank String adminBaseUrl,
        @NotBlank String realm,
        @NotBlank String clientId,
        @NotBlank String clientSecret,
        @NotNull Duration assigneeCacheTtl) {
}
