package com.northwind.taskmanager.user;

// Jackson annotations control how JSON is mapped to Java objects.
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
// Jackson: map a Java name to a differently named JSON field.
import com.fasterxml.jackson.annotation.JsonProperty;
// Logging handle for the class (SLF4J or Logback flavour, see usage).
import org.slf4j.Logger;
// SLF4J: creates a logger for a class.
import org.slf4j.LoggerFactory;
// OpenAPI or Spring: a content type such as application/json (see usage).
import org.springframework.http.MediaType;
// A generic Spring-managed bean (not specifically a service or controller).
import org.springframework.stereotype.Component;
// A map from a key to several values; used here to build an HTML-form style request body.
import org.springframework.util.LinkedMultiValueMap;
// Spring: map with several values per key.
import org.springframework.util.MultiValueMap;
// Spring's modern synchronous HTTP client.
import org.springframework.web.client.RestClient;
// Parent of the exceptions RestClient throws when a call fails (network error, 4xx, 5xx).
import org.springframework.web.client.RestClientException;

// JDK: source of the current time, replaceable in tests.
import java.time.Clock;
// JDK: an amount of time.
import java.time.Duration;
// JDK: a moment on the timeline (UTC).
import java.time.Instant;
// JDK: growable list.
import java.util.ArrayList;
// JDK: helpers for arrays.
import java.util.Arrays;
// JDK: ordered collection.
import java.util.List;
// JDK: null-safe helpers.
import java.util.Objects;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;
// JDK: pipeline of element operations.
import java.util.stream.Stream;

/**
 * Reads assignees from the Keycloak Admin API with the backend's least-privilege service account.
 *
 * <p>The account holds only {@code realm-management/view-users}. That allows listing users and reading their realm
 * role mappings, but not {@code GET /roles/assignee/users}, which also needs {@code view-realm}. So this client lists
 * the realm's users and keeps those whose role mappings contain {@code assignee}: 1 + N calls for N users, cheap at
 * this team size and cached by {@link AssigneeDirectory} (ADR-018 option A).
 */
@Component
public class KeycloakAdminClient {

    // Logger for warnings; "static final" because one logger per class is enough.
    private static final Logger log = LoggerFactory.getLogger(KeycloakAdminClient.class);

    // The realm role that marks a user as assignable.
    static final String ASSIGNEE_REALM_ROLE = "assignee";
    /** Renew the service-account token a little before it expires so it never dies mid-request. */
    private static final Duration TOKEN_RENEWAL_MARGIN = Duration.ofSeconds(30);

    // HTTP client already pointed at Keycloak's base URL.
    private final RestClient restClient;
    private final KeycloakAdminProperties properties;
    private final Clock clock;
    // The service account's access token, reused until shortly before it expires. Guarded by "synchronized" methods.
    private CachedToken cachedToken;

    public KeycloakAdminClient(RestClient.Builder restClientBuilder, KeycloakAdminProperties properties, Clock clock) {
        // Every relative URI used below is resolved against the Keycloak base URL.
        this.restClient = restClientBuilder.baseUrl(properties.adminBaseUrl()).build();
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Returns every enabled realm user holding the {@code assignee} realm role.
     *
     * @throws KeycloakUnavailableException if any Admin API call fails, so callers can answer 503 instead of
     *                                      treating an outage as "nobody is an assignee"
     */
    public List<KeycloakUser> fetchAssignees() {
        try {
            // Log in to Keycloak as the backend (or reuse a still-valid token).
            String token = accessToken();
            return listUsers(token).stream()
                    // Disabled accounts cannot log in, so they must not be offered as assignees.
                    .filter(UserRepresentation::enabled)
                    // One extra call per user to read which realm roles they hold.
                    .filter(user -> hasAssigneeRole(user.id(), token))
                    .map(UserRepresentation::toKeycloakUser)
                    .toList();
        } catch (RestClientException e) {
            // A rejected token (e.g. after a Keycloak restart) must not be reused until its nominal expiry.
            invalidateToken();
            throw new KeycloakUnavailableException("Keycloak Admin API call failed", e);
        }
    }

    /**
     * Reads the realm's users page by page ({@code first}/{@code max}) until a page comes back shorter than the page
     * size, so a realm larger than one page is no longer silently cut off. {@code app.keycloak.max-users} is a hard
     * ceiling against a runaway realm; hitting it is logged because assignees beyond it would be invisible.
     */
    private List<UserRepresentation> listUsers(String token) {
        int pageSize = properties.pageSize();
        int ceiling = properties.maxUsers();
        List<UserRepresentation> users = new ArrayList<>();
        // Index of the first user of the next page.
        int first = 0;
        while (true) {
            // GET one page. "briefRepresentation=true" asks Keycloak for a smaller answer per user.
            UserRepresentation[] page = restClient.get()
                    .uri("/admin/realms/{realm}/users?briefRepresentation=true&first={first}&max={max}",
                            properties.realm(), first, pageSize)
                    // Send the service-account token in the Authorization header.
                    .headers(headers -> headers.setBearerAuth(token))
                    .retrieve()
                    .body(UserRepresentation[].class);
            // A null body is treated as an empty page.
            int received = page == null ? 0 : page.length;
            streamOf(page).forEach(users::add);
            // A short page means that was the last one.
            if (received < pageSize) {
                return users;
            }
            // Move the window forward.
            first += received;
            // Safety stop so a huge realm cannot make us loop (and call Keycloak) without end.
            if (first >= ceiling) {
                log.warn("Keycloak user listing reached the safety ceiling of {} users (app.keycloak.max-users); "
                        + "further users, and their assignee eligibility, are ignored", ceiling);
                // Cut back to exactly the ceiling when the last page overshot it.
                return users.size() > ceiling ? new ArrayList<>(users.subList(0, ceiling)) : users;
            }
        }
    }

    // True when the user's direct realm roles include "assignee" (one HTTP call per user).
    private boolean hasAssigneeRole(String userId, String token) {
        RoleRepresentation[] roles = restClient.get()
                .uri("/admin/realms/{realm}/users/{id}/role-mappings/realm", properties.realm(), userId)
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve()
                .body(RoleRepresentation[].class);
        return streamOf(roles).anyMatch(role -> ASSIGNEE_REALM_ROLE.equals(role.name()));
    }

    // "synchronized": only one thread at a time may run this, so two requests cannot fetch two tokens at once.
    private synchronized String accessToken() {
        Instant now = clock.instant();
        // No token yet, or it is about to expire: get a new one.
        if (cachedToken == null || !now.isBefore(cachedToken.renewAt())) {
            TokenResponse response = requestToken();
            // Renew 30 s before the real expiry so the token cannot expire in the middle of a request.
            Instant renewAt = now.plusSeconds(response.expiresIn()).minus(TOKEN_RENEWAL_MARGIN);
            cachedToken = new CachedToken(response.accessToken(), renewAt);
        }
        return cachedToken.value();
    }

    // OAuth2 "client credentials" grant: the backend proves who it is with its client id and secret.
    private TokenResponse requestToken() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());
        TokenResponse response = restClient.post()
                .uri("/realms/{realm}/protocol/openid-connect/token", properties.realm())
                // The token endpoint expects a form body, not JSON.
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(TokenResponse.class);
        // A 200 answer without a token would be a Keycloak misconfiguration; treat it as a failed call.
        if (response == null || response.accessToken() == null) {
            throw new RestClientException("Token endpoint returned no access token");
        }
        return response;
    }

    // Forget the cached token so the next call logs in again.
    private synchronized void invalidateToken() {
        cachedToken = null;
    }

    // Null-safe helper: an absent array or null elements become an empty/clean stream.
    private static <T> Stream<T> streamOf(T[] items) {
        return items == null ? Stream.empty() : Arrays.stream(items).filter(Objects::nonNull);
    }

    // The token and the moment we should replace it.
    private record CachedToken(String value, Instant renewAt) {
    }

    // The two fields we need from Keycloak's token response; unknown fields are ignored.
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TokenResponse(@JsonProperty("access_token") String accessToken,
                                 @JsonProperty("expires_in") long expiresIn) {
    }

    // The subset of Keycloak's user JSON we read (field names match Keycloak's).
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record UserRepresentation(String id, String username, String firstName, String lastName,
                                      boolean enabled) {

        // Converts to our own type and builds the display name "First Last" (falls back to the username).
        KeycloakUser toKeycloakUser() {
            String fullName = Stream.of(firstName, lastName)
                    // Skip missing parts so we never print "null".
                    .filter(part -> part != null && !part.isBlank())
                    // Join the remaining parts with one space.
                    .reduce((first, last) -> first + " " + last)
                    .orElse(username);
            return new KeycloakUser(UUID.fromString(id), username, fullName);
        }
    }

    // One role entry from the role-mappings response; only its name matters.
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RoleRepresentation(String name) {
    }
}
