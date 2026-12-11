// Package of this file: com.northwind.taskmanager.security.
package com.northwind.taskmanager.security;

// @Bean: a method whose result is managed by Spring.
import org.springframework.context.annotation.Bean;
// @Configuration: this class declares beans.
import org.springframework.context.annotation.Configuration;
// Runs several token checks one after another and reports all failures.
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
// The interface every single token check implements.
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
// The parsed JWT (header + claims).
import org.springframework.security.oauth2.jwt.Jwt;
// Constants for standard claim names such as "aud" and "sub".
import org.springframework.security.oauth2.jwt.JwtClaimNames;
// A ready-made check that tests one claim with a lambda.
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
// Interface that turns the raw token string into a verified Jwt.
import org.springframework.security.oauth2.jwt.JwtDecoder;
// Factory for the standard checks (expiry, not-before, issuer).
import org.springframework.security.oauth2.jwt.JwtValidators;
// The library decoder that downloads Keycloak's public keys and verifies signatures.
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

// JDK: general group of elements.
import java.util.Collection;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

/**
 * Builds the token decoder by hand instead of using Boot's {@code issuer-uri} auto-configuration (ADR-003).
 *
 * <p>The browser reaches Keycloak at {@code http://localhost:8080}, so tokens carry that URL as {@code iss}. Inside
 * Docker the backend can only reach Keycloak as {@code http://keycloak:8080}. Configuring only an issuer would make
 * Spring fetch discovery metadata from an address the container cannot reach (or validate {@code iss} against the
 * wrong host). So signing keys are fetched from the internal JWKS URL while {@code iss} is still compared with the
 * public issuer, and nothing is fetched at startup.
 */
@Configuration(proxyBeanMethods = false)
// Declares the class JwtDecoderConfig.
class JwtDecoderConfig {

    // Spring injects the three settings (issuer, key URL, audience) bound from application.yml / environment.
    @Bean
    JwtDecoder jwtDecoder(SecurityProperties properties) {
        // The decoder downloads Keycloak's public keys from this URL the first time a token arrives
        // (not at startup, so the backend can start before Keycloak is ready). Only RS256 is accepted by default.
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(properties.jwkSetUri()).build();
        // Replace the default checks with our stricter set (see tokenValidator below).
        decoder.setJwtValidator(tokenValidator(properties));
        // Gives the value of decoder back to the caller.
        return decoder;
    }

    /**
     * Signature and algorithm (RS256 only) are checked by the decoder itself; these validators add expiry/not-before,
     * the public issuer, our audience (so tokens minted for other clients are refused) and a UUID subject, which is
     * the stable user id the application keys users by.
     */
    private static OAuth2TokenValidator<Jwt> tokenValidator(SecurityProperties properties) {
        // All checks below must pass; if any fails the request gets 401.
        return new DelegatingOAuth2TokenValidator<>(
                // Standard checks: token not expired, not used before its start time, and "iss" equals our public issuer.
                JwtValidators.createDefaultWithIssuer(properties.issuerUri()),
                // "aud" (audience) says which API the token is for. We insist it contains our backend's name, so a token
                // that Keycloak issued for some other application cannot be replayed against this API.
                new JwtClaimValidator<Collection<String>>(JwtClaimNames.AUD,
                        audiences -> audiences != null && audiences.contains(properties.audience())),
                // "sub" (subject) is the user's id; we require a valid UUID because we use it as our primary key.
                new JwtClaimValidator<String>(JwtClaimNames.SUB, JwtDecoderConfig::isUuid));
    }

    // True only when the text is a well-formed UUID.
    private static boolean isUuid(String subject) {
        // A token without "sub" is rejected.
        if (subject == null) {
            // Answers false to the caller.
            return false;
        }
        // Start of a block where an error is expected and handled.
        try {
            // fromString throws if the text is not a UUID; we only care whether it throws.
            UUID.fromString(subject);
            // Answers true to the caller.
            return true;
        // Handles that error here.
        } catch (IllegalArgumentException notUuid) {
            // Answers false to the caller.
            return false;
        }
    }
}
