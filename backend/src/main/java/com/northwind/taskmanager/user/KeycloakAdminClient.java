package com.northwind.taskmanager.user;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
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

    private static final Logger log = LoggerFactory.getLogger(KeycloakAdminClient.class);

    static final String ASSIGNEE_REALM_ROLE = "assignee";
    /** Renew the service-account token a little before it expires so it never dies mid-request. */
    private static final Duration TOKEN_RENEWAL_MARGIN = Duration.ofSeconds(30);

    private final RestClient restClient;
    private final KeycloakAdminProperties properties;
    private final Clock clock;
    private CachedToken cachedToken;

    public KeycloakAdminClient(RestClient.Builder restClientBuilder, KeycloakAdminProperties properties, Clock clock) {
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
            String token = accessToken();
            return listUsers(token).stream()
                    .filter(UserRepresentation::enabled)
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
        int first = 0;
        while (true) {
            UserRepresentation[] page = restClient.get()
                    .uri("/admin/realms/{realm}/users?briefRepresentation=true&first={first}&max={max}",
                            properties.realm(), first, pageSize)
                    .headers(headers -> headers.setBearerAuth(token))
                    .retrieve()
                    .body(UserRepresentation[].class);
            int received = page == null ? 0 : page.length;
            streamOf(page).forEach(users::add);
            if (received < pageSize) {
                return users;
            }
            first += received;
            if (first >= ceiling) {
                log.warn("Keycloak user listing reached the safety ceiling of {} users (app.keycloak.max-users); "
                        + "further users, and their assignee eligibility, are ignored", ceiling);
                return users.size() > ceiling ? new ArrayList<>(users.subList(0, ceiling)) : users;
            }
        }
    }

    private boolean hasAssigneeRole(String userId, String token) {
        RoleRepresentation[] roles = restClient.get()
                .uri("/admin/realms/{realm}/users/{id}/role-mappings/realm", properties.realm(), userId)
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve()
                .body(RoleRepresentation[].class);
        return streamOf(roles).anyMatch(role -> ASSIGNEE_REALM_ROLE.equals(role.name()));
    }

    private synchronized String accessToken() {
        Instant now = clock.instant();
        if (cachedToken == null || !now.isBefore(cachedToken.renewAt())) {
            TokenResponse response = requestToken();
            Instant renewAt = now.plusSeconds(response.expiresIn()).minus(TOKEN_RENEWAL_MARGIN);
            cachedToken = new CachedToken(response.accessToken(), renewAt);
        }
        return cachedToken.value();
    }

    private TokenResponse requestToken() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());
        TokenResponse response = restClient.post()
                .uri("/realms/{realm}/protocol/openid-connect/token", properties.realm())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(TokenResponse.class);
        if (response == null || response.accessToken() == null) {
            throw new RestClientException("Token endpoint returned no access token");
        }
        return response;
    }

    private synchronized void invalidateToken() {
        cachedToken = null;
    }

    private static <T> Stream<T> streamOf(T[] items) {
        return items == null ? Stream.empty() : Arrays.stream(items).filter(Objects::nonNull);
    }

    private record CachedToken(String value, Instant renewAt) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TokenResponse(@JsonProperty("access_token") String accessToken,
                                 @JsonProperty("expires_in") long expiresIn) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record UserRepresentation(String id, String username, String firstName, String lastName,
                                      boolean enabled) {

        KeycloakUser toKeycloakUser() {
            String fullName = Stream.of(firstName, lastName)
                    .filter(part -> part != null && !part.isBlank())
                    .reduce((first, last) -> first + " " + last)
                    .orElse(username);
            return new KeycloakUser(UUID.fromString(id), username, fullName);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RoleRepresentation(String name) {
    }
}
