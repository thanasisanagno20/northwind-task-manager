package com.northwind.taskmanager.security;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Token validation settings.
 *
 * @param issuerUri public issuer exactly as it appears in the token's {@code iss} claim (the URL the browser uses)
 * @param jwkSetUri URL the backend itself uses to fetch signing keys (inside Docker: the internal Keycloak host)
 * @param audience  value that must be present in the token's {@code aud} claim
 */
@Validated
@ConfigurationProperties("app.security")
public record SecurityProperties(@NotBlank String issuerUri, @NotBlank String jwkSetUri, @NotBlank String audience) {
}
