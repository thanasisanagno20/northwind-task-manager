// Package of this file: com.northwind.taskmanager.user.
package com.northwind.taskmanager.user;

// Bean Validation: text must not be empty or only spaces.
import jakarta.validation.constraints.NotBlank;
// Bean Validation: number must be at least a minimum.
import jakarta.validation.constraints.Min;
// Bean Validation: value must be present.
import jakarta.validation.constraints.NotNull;
// Spring Boot: binds settings from application.yml to a class.
import org.springframework.boot.context.properties.ConfigurationProperties;
// Supplies a default when the property is absent from the configuration.
import org.springframework.boot.context.properties.bind.DefaultValue;
// Spring: validate parameters of this class.
import org.springframework.validation.annotation.Validated;

// JDK: an amount of time.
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
// Validation runs at startup: a blank URL, realm, client id or secret stops the application from starting.
@Validated
// Properties under "app.keycloak.*" (for example app.keycloak.client-secret).
@ConfigurationProperties("app.keycloak")
// Declares the record KeycloakAdminProperties.
public record KeycloakAdminProperties(
        // Where the backend reaches Keycloak inside the Docker network.
        @NotBlank String adminBaseUrl,
        // The realm to read users from ("northwind").
        @NotBlank String realm,
        // The confidential client the backend logs in as.
        @NotBlank String clientId,
        // Its secret; there is no default, it must come from the environment or a secret file.
        @NotBlank String clientSecret,
        // Cache lifetime of the assignee list.
        @NotNull Duration assigneeCacheTtl,
        // Page size 100 unless configured; at least 1 so the paging loop always makes progress.
        @DefaultValue("100") @Min(1) int pageSize,
        // Hard ceiling of 1000 users unless configured.
        @DefaultValue("1000") @Min(1) int maxUsers) {
}
