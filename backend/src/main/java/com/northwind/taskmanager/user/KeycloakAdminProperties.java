package com.northwind.taskmanager.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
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
 * @param pageSize          users requested per Admin API call ({@code first}/{@code max} paging)
 * @param maxUsers          safety ceiling on users read in total; the list is truncated (with a warning) beyond it
 */
@Validated
@ConfigurationProperties("app.keycloak")
public record KeycloakAdminProperties(
        @NotBlank String adminBaseUrl,
        @NotBlank String realm,
        @NotBlank String clientId,
        @NotBlank String clientSecret,
        @NotNull Duration assigneeCacheTtl,
        @DefaultValue("100") @Min(1) int pageSize,
        @DefaultValue("1000") @Min(1) int maxUsers) {
}
