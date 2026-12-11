// Package of this file: com.northwind.taskmanager.common.openapi.
package com.northwind.taskmanager.common.openapi;

// Imports: test base and MockMvc/Hamcrest helpers.
import com.northwind.taskmanager.support.AbstractIntegrationTest;
// JUnit: readable name shown in test reports.
import org.junit.jupiter.api.DisplayName;
// JUnit: marks a test method.
import org.junit.jupiter.api.Test;

// Hamcrest: text contains a substring.
import static org.hamcrest.Matchers.containsString;
// Hamcrest: collection has this item.
import static org.hamcrest.Matchers.hasItem;
// Hamcrest: negates a matcher.
import static org.hamcrest.Matchers.not;
// MockMvc: builds a GET request.
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
// Spring test: check or set the request or response body.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
// Spring test: check or set a header.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
// MockMvc: assert on a JSON field.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
// MockMvc: assert on the HTTP status.
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Checks the generated API documentation (OpenAPI/Swagger). It is enabled for tests via test config; off by default in the app.
class OpenApiIntegrationTest extends AbstractIntegrationTest {

    // Base URL of Keycloak's OpenID Connect endpoints for the realm.
    private static final String OIDC = "http://localhost:8080/realms/northwind/protocol/openid-connect";

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: BON-02: /v3/api-docs is public and lists every endpoint
    @DisplayName("BON-02: /v3/api-docs is public and lists every endpoint")
    // The JSON description must list every endpoint of the API and the main schemas.
    void apiDocsListEndpoints() throws Exception {
        // Calls GET "/v3/api-docs".
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/me'].get").exists())
                .andExpect(jsonPath("$.paths['/api/users/assignees'].get").exists())
                .andExpect(jsonPath("$.paths['/api/tasks'].get").exists())
                .andExpect(jsonPath("$.paths['/api/tasks'].post").exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{id}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{id}'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{id}/status'].patch").exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{id}/history'].get").exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{id}/comments'].get").exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{id}/comments'].post").exists())
                .andExpect(jsonPath("$.components.schemas.StatusHistoryEntry").exists())
                .andExpect(jsonPath("$.components.schemas.Comment").exists());
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: BON-02: the OAuth2 scheme points at Keycloak and applies to every operation
    @DisplayName("BON-02: the OAuth2 scheme points at Keycloak and applies to every operation")
    // The documented login (OAuth2 authorization code) points at Keycloak and applies to all operations.
    void securitySchemeIsKeycloak() throws Exception {
        // Calls GET "/v3/api-docs".
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.securitySchemes.keycloak.type").value("oauth2"))
                .andExpect(jsonPath("$.components.securitySchemes.keycloak.flows.authorizationCode.authorizationUrl")
                        .value(OIDC + "/auth"))
                .andExpect(jsonPath("$.components.securitySchemes.keycloak.flows.authorizationCode.tokenUrl")
                        .value(OIDC + "/token"))
                .andExpect(jsonPath("$.security[0].keycloak").exists());
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: BON-02: problem responses are documented and the token-derived caller is not a parameter
    @DisplayName("BON-02: problem responses are documented and the token-derived caller is not a parameter")
    // Error responses (409/503/404/401) are documented; the internal Caller parameter must not leak into the docs.
    void problemResponsesAreDocumented() throws Exception {
        // Calls GET "/v3/api-docs".
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/tasks/{id}'].put.responses['409'].content['application/problem+json']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{id}'].put.responses['503']").exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{id}/history'].get.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/me'].get.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/me'].get.responses['404']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/tasks'].get.parameters[*].name", not(hasItem("caller"))))
                .andExpect(jsonPath("$.components.schemas.Caller").doesNotExist());
    }

    // Marks the next method as a test that JUnit runs.
    @Test
    // Readable test name in reports: BON-02: Swagger UI is public and configured for PKCE with the Swagger client
    @DisplayName("BON-02: Swagger UI is public and configured for PKCE with the Swagger client")
    // The Swagger UI page redirects to its real page, is configured with the redirect URL, and logs in with PKCE using the dedicated Swagger client.
    void swaggerUiIsServed() throws Exception {
        // Calls GET "/swagger-ui.html".
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("/swagger-ui/index.html")));
        // Calls GET "/v3/api-docs/swagger-config".
        mockMvc.perform(get("/v3/api-docs/swagger-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.oauth2RedirectUrl").value(containsString("/swagger-ui/oauth2-redirect.html")));
        // Calls GET "/swagger-ui/swagger-initializer.js".
        mockMvc.perform(get("/swagger-ui/swagger-initializer.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"clientId\":\"task-manager-swagger\"")))
                .andExpect(content().string(containsString("\"usePkceWithAuthorizationCodeGrant\":true")));
    }
}
