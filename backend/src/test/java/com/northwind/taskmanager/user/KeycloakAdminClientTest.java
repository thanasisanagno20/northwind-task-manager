package com.northwind.taskmanager.user;

import com.northwind.taskmanager.support.MutableClock;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.BeforeEach;
import org.slf4j.LoggerFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** Exercises the real HTTP exchange with Keycloak against a stubbed server (ADR-018 option A). */
class KeycloakAdminClientTest {

    private static final String BASE = "http://keycloak.test";
    private static final String TOKEN_URL = BASE + "/realms/northwind/protocol/openid-connect/token";
    private static final String USERS_URL = BASE + "/admin/realms/northwind/users?briefRepresentation=true&first=0&max=100";
    private static final String BOB_ID = "b0b00000-0000-4000-8000-000000000002";
    private static final String ALICE_ID = "a11ce000-0000-4000-8000-000000000001";
    private static final String GHOST_ID = "90570000-0000-4000-8000-000000000009";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-09T10:00:00Z"));
    private MockRestServiceServer server;
    private KeycloakAdminClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = clientWith(builder, 100, 1000);
    }

    private KeycloakAdminClient clientWith(RestClient.Builder builder, int pageSize, int maxUsers) {
        KeycloakAdminProperties properties = new KeycloakAdminProperties(
                BASE, "northwind", "task-manager-backend", "test-secret", Duration.ofSeconds(60), pageSize, maxUsers);
        return new KeycloakAdminClient(builder, properties, clock);
    }

    private KeycloakAdminClient pagedClient(int pageSize, int maxUsers) {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        return clientWith(builder, pageSize, maxUsers);
    }

    private static String pageUrl(int first, int max) {
        return BASE + "/admin/realms/northwind/users?briefRepresentation=true&first=" + first + "&max=" + max;
    }

    private static String userJson(int n) {
        return "{\"id\":\"%s\",\"username\":\"user%d\",\"enabled\":true}".formatted(new UUID(0, n), n);
    }

    private void expectPage(int first, int max, int... userNumbers) {
        String body = java.util.Arrays.stream(userNumbers).mapToObj(KeycloakAdminClientTest::userJson)
                .collect(java.util.stream.Collectors.joining(",", "[", "]"));
        server.expect(requestTo(pageUrl(first, max))).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    private void expectAssigneeRole(int userNumber) {
        server.expect(requestTo(BASE + "/admin/realms/northwind/users/" + new UUID(0, userNumber)
                        + "/role-mappings/realm"))
                .andRespond(withSuccess("[{\"name\":\"assignee\"}]", MediaType.APPLICATION_JSON));
    }

    @Test
    @DisplayName("Every page is read until one comes back shorter than the page size")
    void readsAllPages() {
        client = pagedClient(2, 1000);
        expectToken("token-1", 300);
        expectPage(0, 2, 1, 2);
        expectPage(2, 2, 3);
        for (int n = 1; n <= 3; n++) {
            expectAssigneeRole(n);
        }

        assertThat(client.fetchAssignees()).extracting(KeycloakUser::username)
                .containsExactly("user1", "user2", "user3");
        server.verify();
    }

    @Test
    @DisplayName("A user count that is an exact multiple of the page size ends with an empty page")
    void exactMultipleEndsWithEmptyPage() {
        client = pagedClient(2, 1000);
        expectToken("token-1", 300);
        expectPage(0, 2, 1, 2);
        expectPage(2, 2, 3, 4);
        expectPage(4, 2);
        for (int n = 1; n <= 4; n++) {
            expectAssigneeRole(n);
        }

        assertThat(client.fetchAssignees()).hasSize(4);
        server.verify();
    }

    @Test
    @DisplayName("The safety ceiling truncates the list and logs a warning")
    void ceilingTruncatesAndWarns() {
        Logger logger = (Logger) LoggerFactory.getLogger(KeycloakAdminClient.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            client = pagedClient(2, 3);
            expectToken("token-1", 300);
            expectPage(0, 2, 1, 2);
            expectPage(2, 2, 3, 4);
            for (int n = 1; n <= 3; n++) {
                expectAssigneeRole(n);
            }

            assertThat(client.fetchAssignees()).extracting(KeycloakUser::username)
                    .containsExactly("user1", "user2", "user3");
            server.verify();
            assertThat(appender.list).anySatisfy(event -> {
                assertThat(event.getLevel()).isEqualTo(Level.WARN);
                assertThat(event.getFormattedMessage()).contains("safety ceiling of 3");
            });
        } finally {
            logger.detachAppender(appender);
        }
    }

    @Test
    @DisplayName("A Keycloak error on a later page is still reported as unavailable")
    void laterPageFailureIsReportedAsUnavailable() {
        client = pagedClient(2, 1000);
        expectToken("token-1", 300);
        expectPage(0, 2, 1, 2);
        server.expect(requestTo(pageUrl(2, 2))).andRespond(withServerError());

        assertThatThrownBy(() -> client.fetchAssignees()).isInstanceOf(KeycloakUnavailableException.class);
    }

    @Test
    @DisplayName("FR-27: lists realm users and keeps only enabled users holding the assignee realm role")
    void keepsOnlyEnabledAssignees() {
        expectToken("token-1", 300);
        expectUsers("token-1");
        expectRoles(BOB_ID, "token-1", "[{\"name\":\"default-roles-northwind\"},{\"name\":\"assignee\"}]");
        expectRoles(ALICE_ID, "token-1", "[{\"name\":\"assigner\"}]");

        assertThat(client.fetchAssignees())
                .containsExactly(new KeycloakUser(UUID.fromString(BOB_ID), "bob", "Bob Brown"));
        server.verify();
    }

    @Test
    @DisplayName("SEC-09: the service-account token is reused until shortly before it expires")
    void reusesTokenUntilShortlyBeforeExpiry() {
        expectToken("token-1", 300);
        expectEmptyUserList("token-1");
        expectEmptyUserList("token-1");
        expectToken("token-2", 300);
        expectEmptyUserList("token-2");

        client.fetchAssignees();
        clock.advance(Duration.ofSeconds(260));
        client.fetchAssignees();
        clock.advance(Duration.ofSeconds(20));
        client.fetchAssignees();

        server.verify();
    }

    @Test
    @DisplayName("An unreachable Keycloak is reported as unavailable, not as an empty assignee list")
    void connectionFailureIsReportedAsUnavailable() {
        server.expect(requestTo(TOKEN_URL)).andRespond(withException(new IOException("Connection refused")));

        assertThatThrownBy(() -> client.fetchAssignees()).isInstanceOf(KeycloakUnavailableException.class);
    }

    @Test
    @DisplayName("A failing Admin API call discards the cached token so the next attempt starts fresh")
    void failureDiscardsCachedToken() {
        expectToken("token-1", 300);
        server.expect(requestTo(USERS_URL)).andRespond(withServerError());
        expectToken("token-2", 300);
        expectEmptyUserList("token-2");

        assertThatThrownBy(() -> client.fetchAssignees()).isInstanceOf(KeycloakUnavailableException.class);
        assertThat(client.fetchAssignees()).isEmpty();
        server.verify();
    }

    private void expectToken(String token, int expiresInSeconds) {
        server.expect(ExpectedCount.once(), requestTo(TOKEN_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(content().formDataContains(Map.of(
                        "grant_type", "client_credentials",
                        "client_id", "task-manager-backend",
                        "client_secret", "test-secret")))
                .andRespond(withSuccess("""
                        {"access_token":"%s","expires_in":%d,"token_type":"Bearer"}"""
                        .formatted(token, expiresInSeconds), MediaType.APPLICATION_JSON));
    }

    private void expectUsers(String token) {
        server.expect(requestTo(USERS_URL))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer " + token))
                .andRespond(withSuccess("""
                        [{"id":"%s","username":"bob","firstName":"Bob","lastName":"Brown","enabled":true},
                         {"id":"%s","username":"alice","firstName":"Alice","lastName":"Anderson","enabled":true},
                         {"id":"%s","username":"ghost","firstName":"Gone","lastName":"User","enabled":false}]"""
                        .formatted(BOB_ID, ALICE_ID, GHOST_ID), MediaType.APPLICATION_JSON));
    }

    private void expectEmptyUserList(String token) {
        server.expect(requestTo(USERS_URL))
                .andExpect(header("Authorization", "Bearer " + token))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));
    }

    private void expectRoles(String userId, String token, String rolesJson) {
        server.expect(requestTo(BASE + "/admin/realms/northwind/users/" + userId + "/role-mappings/realm"))
                .andExpect(header("Authorization", "Bearer " + token))
                .andRespond(withSuccess(rolesJson, MediaType.APPLICATION_JSON));
    }
}
