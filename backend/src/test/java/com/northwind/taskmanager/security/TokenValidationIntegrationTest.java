package com.northwind.taskmanager.security;

// Imports: Nimbus JOSE (a library that builds and signs real JWTs), a tiny JDK HTTP server, Spring test tools, Java utilities.
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.northwind.taskmanager.support.TestcontainersConfiguration;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code jwt()} in the other tests bypasses the decoder, so this test signs real tokens with a throw-away RSA key
 * served from a stub JWKS endpoint and sends them through the production {@code JwtDecoder} (SEC-03).
 */
// Starts the whole application. It does not extend the shared base because it needs its own JWKS setting.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
// Sends REAL signed tokens through the real JwtDecoder: a valid one passes, and every kind of bad token is refused.
class TokenValidationIntegrationTest {

    // What a valid token must contain: the public issuer URL, our audience, and a UUID subject.
    private static final String ISSUER = "http://localhost:8080/realms/northwind";
    private static final String AUDIENCE = "task-manager-backend";
    private static final String ALICE_ID = "a11ce000-0000-4000-8000-000000000001";

    // A throw-away RSA key pair generated for this test, and a stub server that publishes its public half (like Keycloak's JWKS endpoint).
    private static final RSAKey SIGNING_KEY = generateKey("test-key");
    private static final HttpServer JWKS_SERVER = startJwksServer(new JWKSet(SIGNING_KEY.toPublicJWK()));

    @Autowired
    private MockMvc mockMvc;

    // Point the application's JWKS setting at the stub server's random port before Spring starts.
    @DynamicPropertySource
    static void useStubJwks(DynamicPropertyRegistry registry) {
        registry.add("app.security.jwk-set-uri",
                () -> "http://127.0.0.1:" + JWKS_SERVER.getAddress().getPort() + "/certs");
    }

    // Stop the stub server when the tests are done.
    @AfterAll
    static void stopJwksServer() {
        JWKS_SERVER.stop(0);
    }

    @Test
    @DisplayName("SEC-03: a correctly signed token with public issuer and our audience is accepted")
    // A correctly signed token with the right issuer and audience works: /api/me answers 200.
    void validTokenIsAccepted() throws Exception {
        callMe(sign(SIGNING_KEY, claims -> claims))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.role").value("ASSIGNER"));
    }

    @Test
    @DisplayName("SEC-03: a token whose issuer is the internal Keycloak URL is rejected")
    // The internal Keycloak URL as issuer is not accepted: only the public issuer counts.
    void wrongIssuerIsRejected() throws Exception {
        expectInvalidToken(sign(SIGNING_KEY, claims -> claims.issuer("http://keycloak:8080/realms/northwind")));
    }

    @Test
    @DisplayName("SEC-03: a token minted for another audience is rejected")
    // A token minted for another client (audience "account" only) is refused.
    void wrongAudienceIsRejected() throws Exception {
        expectInvalidToken(sign(SIGNING_KEY, claims -> claims.audience("account")));
    }

    @Test
    @DisplayName("SEC-03: an expired token is rejected")
    // A token that expired 10 minutes ago is refused.
    void expiredTokenIsRejected() throws Exception {
        Instant past = Instant.now().minus(Duration.ofMinutes(10));
        expectInvalidToken(sign(SIGNING_KEY, claims -> claims
                .issueTime(Date.from(past.minus(Duration.ofMinutes(5))))
                .expirationTime(Date.from(past))));
    }

    @Test
    @DisplayName("SEC-03: a token signed with a key that is not in the realm's JWKS is rejected")
    // Same key id but a different key: the signature does not verify against the published key.
    void foreignSignatureIsRejected() throws Exception {
        expectInvalidToken(sign(generateKey("test-key"), claims -> claims));
    }

    @Test
    @DisplayName("SEC-03: a token whose subject is not a Keycloak user id is rejected")
    // The subject must be a UUID (a Keycloak user id); "alice" is refused.
    void nonUuidSubjectIsRejected() throws Exception {
        expectInvalidToken(sign(SIGNING_KEY, claims -> claims.subject("alice")));
    }

    // Helper: call /api/me with a Bearer token.
    private ResultActions callMe(String token) throws Exception {
        return mockMvc.perform(get("/api/me").header("Authorization", "Bearer " + token));
    }

    // Helper: assert a 401 with the invalid_token challenge and our problem type.
    private void expectInvalidToken(String token) throws Exception {
        callMe(token)
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", containsString("invalid_token")))
                .andExpect(jsonPath("$.type").value("https://northwind.example/problems/unauthenticated"));
    }

    // Helper: builds claims for a valid Alice token, lets the test change one thing, signs it with the given key and returns the compact JWT text.
    private static String sign(RSAKey key, UnaryOperator<JWTClaimsSet.Builder> customizer) throws Exception {
        Instant now = Instant.now();
        // The claims a Keycloak access token would carry; audience includes both our API and "account", like the real tokens.
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .audience(List.of(AUDIENCE, "account"))
                .subject(ALICE_ID)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(Duration.ofMinutes(5))))
                .claim("preferred_username", "alice")
                .claim("name", "Alice Anderson")
                .claim("realm_access", Map.of("roles", List.of("assigner", "default-roles-northwind")));
        // RS256 header with the key id, then sign with the private key.
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).type(JOSEObjectType.JWT).build(),
                customizer.apply(claims).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    // Helper: generate a 2048-bit RSA key pair.
    private static RSAKey generateKey(String keyId) {
        try {
            return new RSAKeyGenerator(2048).keyID(keyId).generate();
        } catch (Exception e) {
            throw new IllegalStateException("Cannot generate test RSA key", e);
        }
    }

    // Helper: start a minimal HTTP server on a random local port that answers /certs with the public key set.
    private static HttpServer startJwksServer(JWKSet jwks) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            byte[] body = jwks.toString().getBytes(StandardCharsets.UTF_8);
            server.createContext("/certs", exchange -> {
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(body);
                }
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
