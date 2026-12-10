// Package of this file: com.northwind.taskmanager.user.
package com.northwind.taskmanager.user;

// Imports: the fake clock, logback (to capture log lines), JUnit, Spring's mock REST server and AssertJ.
import com.northwind.taskmanager.support.MutableClock;
// Logback log level (INFO, ERROR ...), used in tests to capture logs.
import ch.qos.logback.classic.Level;
// Logging handle for the class (SLF4J or Logback flavour, see usage).
import ch.qos.logback.classic.Logger;
// One captured log record, read by tests.
import ch.qos.logback.classic.spi.ILoggingEvent;
// Log appender that keeps records in a list so a test can inspect them.
import ch.qos.logback.core.read.ListAppender;
// JUnit: runs before every test.
import org.junit.jupiter.api.BeforeEach;
// SLF4J: creates a logger for a class.
import org.slf4j.LoggerFactory;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;
// Spring: GET, POST, PUT ...
import org.springframework.http.HttpMethod;
// OpenAPI or Spring: a content type such as application/json (see usage).
import org.springframework.http.MediaType;
// Spring test: how many calls a fake server expects.
import org.springframework.test.web.client.ExpectedCount;
// Spring test: fake server for RestClient calls.
import org.springframework.test.web.client.MockRestServiceServer;
// Spring: HTTP client used to call Keycloak.
import org.springframework.web.client.RestClient;

// JDK: input/output failure.
import java.io.IOException;
// JDK: an amount of time.
import java.time.Duration;
// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: key to value collection.
import java.util.Map;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

// AssertJ: fluent assertion entry point.
import static org.assertj.core.api.Assertions.assertThat;
// AssertJ: asserts the thrown exception.
import static org.assertj.core.api.Assertions.assertThatThrownBy;
// Spring test: check or set the request or response body.
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
// Spring test: check or set a header.
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
// Spring test: check the HTTP method of a call.
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
// Spring test: check the URL of a call.
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
// Spring test: fake server throws.
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
// Spring test: fake server answers 500.
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
// Spring test: fake server answers 200.
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** Exercises the real HTTP exchange with Keycloak against a stubbed server (ADR-018 option A). */
// Unit tests of the Keycloak Admin client. No real Keycloak: MockRestServiceServer plays Keycloak and checks every request.
class KeycloakAdminClientTest {

    // The fake server's base address and the exact URLs the client is expected to call.
    private static final String BASE = "http://keycloak.test";
    // Constant TOKEN_URL = BASE + "/realms/northwind/protocol/openid-connect....
    private static final String TOKEN_URL = BASE + "/realms/northwind/protocol/openid-connect/token";
    // Constant USERS_URL = BASE + "/admin/realms/northwind/users?briefRepres....
    private static final String USERS_URL = BASE + "/admin/realms/northwind/users?briefRepresentation=true&first=0&max=100";
    // Ids of three sample users (Bob and Alice are real realm users; "ghost" is a disabled one).
    private static final String BOB_ID = "b0b00000-0000-4000-8000-000000000002";
    // Constant ALICE_ID = "a11ce000-0000-4000-8000-000000000001".
    private static final String ALICE_ID = "a11ce000-0000-4000-8000-000000000001";
    // Constant GHOST_ID = "90570000-0000-4000-8000-000000000009".
    private static final String GHOST_ID = "90570000-0000-4000-8000-000000000009";

    // A controllable clock (to test token expiry), the fake server and the client under test.
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-09T10:00:00Z"));
    // Field server of type MockRestServiceServer.
    private MockRestServiceServer server;
    // Field client of type KeycloakAdminClient.
    private KeycloakAdminClient client;

    // Build a client wired to the fake server, with page size 100 and ceiling 1000.
    @BeforeEach
    void setUp() {
        // Local value builder: RestClient.builder().
        RestClient.Builder builder = RestClient.builder();
        // Create the fake Keycloak server.
        server = MockRestServiceServer.bindTo(builder).build();
        // Create the object under test with the fake collaborators.
        client = clientWith(builder, 100, 1000);
    }

    // Helper: build a client with the given page size and ceiling.
    private KeycloakAdminClient clientWith(RestClient.Builder builder, int pageSize, int maxUsers) {
        // Settings for the client under test.
        KeycloakAdminProperties properties = new KeycloakAdminProperties(
                BASE, "northwind", "task-manager-backend", "test-secret", Duration.ofSeconds(60), pageSize, maxUsers);
        // Gives back new KeycloakAdminClient(builder, properties, clock).
        return new KeycloakAdminClient(builder, properties, clock);
    }

    // Helper: same, but also (re)creates the fake server so a test can use small pages.
    private KeycloakAdminClient pagedClient(int pageSize, int maxUsers) {
        // Local value builder: RestClient.builder().
        RestClient.Builder builder = RestClient.builder();
        // Create the fake Keycloak server.
        server = MockRestServiceServer.bindTo(builder).build();
        // Gives back clientWith(builder, pageSize, maxUsers).
        return clientWith(builder, pageSize, maxUsers);
    }

    // Helper: the URL of one page of users.
    private static String pageUrl(int first, int max) {
        // Gives back BASE + "/admin/realms/northwind/users?briefRepresentation=t....
        return BASE + "/admin/realms/northwind/users?briefRepresentation=true&first=" + first + "&max=" + max;
    }

    // Helper: JSON of an enabled user number n (ids are 0-0-0-0-n style UUIDs).
    private static String userJson(int n) {
        // Gives back "{\"id\":\"%s\",\"username\":\"user%d\",\"enabled\":true}".....
        return "{\"id\":\"%s\",\"username\":\"user%d\",\"enabled\":true}".formatted(new UUID(0, n), n);
    }

    // Helper: expect a request for this page and answer with the given users.
    private void expectPage(int first, int max, int... userNumbers) {
        // Build the JSON array of users for the fake page.
        String body = java.util.Arrays.stream(userNumbers).mapToObj(KeycloakAdminClientTest::userJson)
                .collect(java.util.stream.Collectors.joining(",", "[", "]"));
        // Tell the fake server which call to expect and how to answer it.
        server.expect(requestTo(pageUrl(first, max))).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    // Helper: expect the role lookup of user n and answer that they have the assignee role.
    private void expectAssigneeRole(int userNumber) {
        // Tell the fake server which call to expect and how to answer it.
        server.expect(requestTo(BASE + "/admin/realms/northwind/users/" + new UUID(0, userNumber)
                        + "/role-mappings/realm"))
                .andRespond(withSuccess("[{\"name\":\"assignee\"}]", MediaType.APPLICATION_JSON));
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: Every page is read until one comes back shorter than the page size
    @DisplayName("Every page is read until one comes back shorter than the page size")
    // Page size 2 with three users: page 1 is full, page 2 is shorter, so reading stops there.
    void readsAllPages() {
        // Create the object under test with the fake collaborators.
        client = pagedClient(2, 1000);
        // Program the fake Keycloak: token.
        expectToken("token-1", 300);
        // Program the fake Keycloak: page.
        expectPage(0, 2, 1, 2);
        // Program the fake Keycloak: page.
        expectPage(2, 2, 3);
        // Loop over the values: int n = 1; n <= 3; n++.
        for (int n = 1; n <= 3; n++) {
            // Program the fake Keycloak: assignee role.
            expectAssigneeRole(n);
        }

        // Assertion: assertThat(client.fetchAssignees()).extracting(KeycloakUser::username)
        assertThat(client.fetchAssignees()).extracting(KeycloakUser::username)
                .containsExactly("user1", "user2", "user3");
        // Check that every call the fake server expected really happened.
        server.verify();
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A user count that is an exact multiple of the page size ends with an empty page
    @DisplayName("A user count that is an exact multiple of the page size ends with an empty page")
    // Four users with page size 2: a full second page forces one more request, which is empty and ends the loop.
    void exactMultipleEndsWithEmptyPage() {
        // Create the object under test with the fake collaborators.
        client = pagedClient(2, 1000);
        // Program the fake Keycloak: token.
        expectToken("token-1", 300);
        // Program the fake Keycloak: page.
        expectPage(0, 2, 1, 2);
        // Program the fake Keycloak: page.
        expectPage(2, 2, 3, 4);
        // Program the fake Keycloak: page.
        expectPage(4, 2);
        // Loop over the values: int n = 1; n <= 4; n++.
        for (int n = 1; n <= 4; n++) {
            // Program the fake Keycloak: assignee role.
            expectAssigneeRole(n);
        }

        // Checks that client.fetchAssignees() has size 4.
        assertThat(client.fetchAssignees()).hasSize(4);
        // Check that every call the fake server expected really happened.
        server.verify();
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: The safety ceiling truncates the list and logs a warning
    @DisplayName("The safety ceiling truncates the list and logs a warning")
    // A safety ceiling of 3 users: the list is cut at 3 and a WARN log line is written.
    void ceilingTruncatesAndWarns() {
        // Attach a temporary log collector to the client's logger so the test can read what was logged.
        Logger logger = (Logger) LoggerFactory.getLogger(KeycloakAdminClient.class);
        // Local value appender: new ListAppender<>().
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        // Capture the log output so the test can read it.
        appender.start();
        // Capture the log output so the test can read it.
        logger.addAppender(appender);
        // Start of a block where an error is expected and handled.
        try {
            // Create the object under test with the fake collaborators.
            client = pagedClient(2, 3);
            // Program the fake Keycloak: token.
            expectToken("token-1", 300);
            // Program the fake Keycloak: page.
            expectPage(0, 2, 1, 2);
            // Program the fake Keycloak: page.
            expectPage(2, 2, 3, 4);
            // Loop over the values: int n = 1; n <= 3; n++.
            for (int n = 1; n <= 3; n++) {
                // Program the fake Keycloak: assignee role.
                expectAssigneeRole(n);
            }

            // Assertion: assertThat(client.fetchAssignees()).extracting(KeycloakUser::username)
            assertThat(client.fetchAssignees()).extracting(KeycloakUser::username)
                    .containsExactly("user1", "user2", "user3");
            // Check that every call the fake server expected really happened.
            server.verify();
            // Assertion: assertThat(appender.list).anySatisfy(event -> {
            assertThat(appender.list).anySatisfy(event -> {
                // Checks that event.getLevel() equals Level.WARN.
                assertThat(event.getLevel()).isEqualTo(Level.WARN);
                // Checks that event.getFormattedMessage() contains "safety ceiling of 3".
                assertThat(event.getFormattedMessage()).contains("safety ceiling of 3");
            });
        // Always runs, even after an error: cleanup.
        } finally {
            // Always remove the collector, even if an assertion fails.
            logger.detachAppender(appender);
        }
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A Keycloak error on a later page is still reported as unavailable
    @DisplayName("A Keycloak error on a later page is still reported as unavailable")
    // If page 2 fails with a server error, the whole call reports "Keycloak unavailable" instead of returning a partial list.
    void laterPageFailureIsReportedAsUnavailable() {
        // Create the object under test with the fake collaborators.
        client = pagedClient(2, 1000);
        // Program the fake Keycloak: token.
        expectToken("token-1", 300);
        // Program the fake Keycloak: page.
        expectPage(0, 2, 1, 2);
        // Tell the fake server which call to expect and how to answer it.
        server.expect(requestTo(pageUrl(2, 2))).andRespond(withServerError());

        // Assertion: assertThatThrownBy(() -> client.fetchAssignees()).isInstanceOf(KeycloakUnavaila...
        assertThatThrownBy(() -> client.fetchAssignees()).isInstanceOf(KeycloakUnavailableException.class);
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: FR-27: lists realm users and keeps only enabled users holding the assignee realm role
    @DisplayName("FR-27: lists realm users and keeps only enabled users holding the assignee realm role")
    // Of three users: Bob (assignee) is kept, Alice (assigner) is not, and the disabled ghost is dropped before any role lookup.
    void keepsOnlyEnabledAssignees() {
        // Program the fake Keycloak: token.
        expectToken("token-1", 300);
        // Program the fake Keycloak: users.
        expectUsers("token-1");
        // Program the fake Keycloak: roles.
        expectRoles(BOB_ID, "token-1", "[{\"name\":\"default-roles-northwind\"},{\"name\":\"assignee\"}]");
        // Program the fake Keycloak: roles.
        expectRoles(ALICE_ID, "token-1", "[{\"name\":\"assigner\"}]");

        // Assertion: assertThat(client.fetchAssignees())
        assertThat(client.fetchAssignees())
                .containsExactly(new KeycloakUser(UUID.fromString(BOB_ID), "bob", "Bob Brown"));
        // Check that every call the fake server expected really happened.
        server.verify();
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: SEC-09: the service-account token is reused until shortly before it expires
    @DisplayName("SEC-09: the service-account token is reused until shortly before it expires")
    // The service token lasts 300s: it is reused at 260s, and a new one is fetched at 280s (shortly before expiry).
    void reusesTokenUntilShortlyBeforeExpiry() {
        // Program the fake Keycloak: token.
        expectToken("token-1", 300);
        // Program the fake Keycloak: empty user list.
        expectEmptyUserList("token-1");
        // Program the fake Keycloak: empty user list.
        expectEmptyUserList("token-1");
        // Program the fake Keycloak: token.
        expectToken("token-2", 300);
        // Program the fake Keycloak: empty user list.
        expectEmptyUserList("token-2");

        // Ask the client for the assignees.
        client.fetchAssignees();
        // Move the test clock forward.
        clock.advance(Duration.ofSeconds(260));
        // Ask the client for the assignees.
        client.fetchAssignees();
        // Move the test clock forward.
        clock.advance(Duration.ofSeconds(20));
        // Ask the client for the assignees.
        client.fetchAssignees();

        // Check that every call the fake server expected really happened.
        server.verify();
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: An unreachable Keycloak is reported as unavailable, not as an empty assignee list
    @DisplayName("An unreachable Keycloak is reported as unavailable, not as an empty assignee list")
    // A network failure becomes KeycloakUnavailableException, not an empty list (which would wrongly reject every assignee).
    void connectionFailureIsReportedAsUnavailable() {
        // Tell the fake server which call to expect and how to answer it.
        server.expect(requestTo(TOKEN_URL)).andRespond(withException(new IOException("Connection refused")));

        // Assertion: assertThatThrownBy(() -> client.fetchAssignees()).isInstanceOf(KeycloakUnavaila...
        assertThatThrownBy(() -> client.fetchAssignees()).isInstanceOf(KeycloakUnavailableException.class);
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: A failing Admin API call discards the cached token so the next attempt starts fresh
    @DisplayName("A failing Admin API call discards the cached token so the next attempt starts fresh")
    // After a failed Admin call the cached token is thrown away, so the next attempt asks for a fresh one.
    void failureDiscardsCachedToken() {
        // Program the fake Keycloak: token.
        expectToken("token-1", 300);
        // Tell the fake server which call to expect and how to answer it.
        server.expect(requestTo(USERS_URL)).andRespond(withServerError());
        // Program the fake Keycloak: token.
        expectToken("token-2", 300);
        // Program the fake Keycloak: empty user list.
        expectEmptyUserList("token-2");

        // Assertion: assertThatThrownBy(() -> client.fetchAssignees()).isInstanceOf(KeycloakUnavaila...
        assertThatThrownBy(() -> client.fetchAssignees()).isInstanceOf(KeycloakUnavailableException.class);
        // Checks that client.fetchAssignees() is empty.
        assertThat(client.fetchAssignees()).isEmpty();
        // Check that every call the fake server expected really happened.
        server.verify();
    }

    // Helper: expect the client-credentials token request (checks the form fields) and answer with a token.
    private void expectToken(String token, int expiresInSeconds) {
        // Tell the fake server which call to expect and how to answer it.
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

    // Helper: answer the first page with Bob, Alice and a disabled user.
    private void expectUsers(String token) {
        // Tell the fake server which call to expect and how to answer it.
        server.expect(requestTo(USERS_URL))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer " + token))
                .andRespond(withSuccess("""
                        [{"id":"%s","username":"bob","firstName":"Bob","lastName":"Brown","enabled":true},
                         {"id":"%s","username":"alice","firstName":"Alice","lastName":"Anderson","enabled":true},
                         {"id":"%s","username":"ghost","firstName":"Gone","lastName":"User","enabled":false}]"""
                        .formatted(BOB_ID, ALICE_ID, GHOST_ID), MediaType.APPLICATION_JSON));
    }

    // Helper: answer a users request with an empty list (checks the bearer token used).
    private void expectEmptyUserList(String token) {
        // Tell the fake server which call to expect and how to answer it.
        server.expect(requestTo(USERS_URL))
                .andExpect(header("Authorization", "Bearer " + token))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));
    }

    // Helper: answer a role-mapping lookup for one user.
    private void expectRoles(String userId, String token, String rolesJson) {
        // Tell the fake server which call to expect and how to answer it.
        server.expect(requestTo(BASE + "/admin/realms/northwind/users/" + userId + "/role-mappings/realm"))
                .andExpect(header("Authorization", "Bearer " + token))
                .andRespond(withSuccess(rolesJson, MediaType.APPLICATION_JSON));
    }
}
