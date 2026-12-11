// Package of this file: com.northwind.taskmanager.security.
package com.northwind.taskmanager.security;

// Bean-validation rule: the text must contain at least one non-blank character.
import jakarta.validation.constraints.NotBlank;
// Binds properties with the given prefix (here "app.security") to the fields of this record.
import org.springframework.boot.context.properties.ConfigurationProperties;
// Makes Spring run the validation annotations when the properties are loaded (startup fails if one is blank).
import org.springframework.validation.annotation.Validated;

/**
 * Token validation settings.
 *
 * @param issuerUri public issuer exactly as it appears in the token's {@code iss} claim (the URL the browser uses)
 * @param jwkSetUri URL the backend itself uses to fetch signing keys (inside Docker: the internal Keycloak host)
 * @param audience  value that must be present in the token's {@code aud} claim
 */
// Fail fast: if any of the three values is missing or blank, the application refuses to start.
@Validated
// "app.security.issuer-uri" in application.yml (or APP_SECURITY_ISSUER_URI in the environment) fills issuerUri, etc.
@ConfigurationProperties("app.security")
// A record is an immutable data holder; Spring creates it through its constructor.
public record SecurityProperties(@NotBlank String issuerUri, @NotBlank String jwkSetUri, @NotBlank String audience) {
}
