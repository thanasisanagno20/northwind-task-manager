package com.northwind.taskmanager.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.util.Collection;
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
class JwtDecoderConfig {

    @Bean
    JwtDecoder jwtDecoder(SecurityProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(properties.jwkSetUri()).build();
        decoder.setJwtValidator(tokenValidator(properties));
        return decoder;
    }

    /**
     * Signature and algorithm (RS256 only) are checked by the decoder itself; these validators add expiry/not-before,
     * the public issuer, our audience (so tokens minted for other clients are refused) and a UUID subject, which is
     * the stable user id the application keys users by.
     */
    private static OAuth2TokenValidator<Jwt> tokenValidator(SecurityProperties properties) {
        return new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(properties.issuerUri()),
                new JwtClaimValidator<Collection<String>>(JwtClaimNames.AUD,
                        audiences -> audiences != null && audiences.contains(properties.audience())),
                new JwtClaimValidator<String>(JwtClaimNames.SUB, JwtDecoderConfig::isUuid));
    }

    private static boolean isUuid(String subject) {
        if (subject == null) {
            return false;
        }
        try {
            UUID.fromString(subject);
            return true;
        } catch (IllegalArgumentException notUuid) {
            return false;
        }
    }
}
