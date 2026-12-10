package com.northwind.taskmanager.common.openapi;

// The OpenAPI model classes below describe the API as a Java object tree that springdoc turns into JSON.
import com.northwind.taskmanager.security.Caller;
// Our own class SecurityProperties (package security).
import com.northwind.taskmanager.security.SecurityProperties;
// OpenAPI: reusable parts of the API description (schemas, security schemes).
import io.swagger.v3.oas.models.Components;
// OpenAPI: the root object of the generated API description.
import io.swagger.v3.oas.models.OpenAPI;
// OpenAPI: one endpoint (method + path) in the description.
import io.swagger.v3.oas.models.Operation;
// OpenAPI: title, version and text of the API.
import io.swagger.v3.oas.models.info.Info;
// OpenAPI: schema of a JSON array.
import io.swagger.v3.oas.models.media.ArraySchema;
// OpenAPI: the body content of a request or response.
import io.swagger.v3.oas.models.media.Content;
// OpenAPI: schema of an integer.
import io.swagger.v3.oas.models.media.IntegerSchema;
// OpenAPI or Spring: a content type such as application/json (see usage).
import io.swagger.v3.oas.models.media.MediaType;
// OpenAPI: schema of a JSON object.
import io.swagger.v3.oas.models.media.ObjectSchema;
// OpenAPI: generic schema of a value.
import io.swagger.v3.oas.models.media.Schema;
// OpenAPI: schema of a string.
import io.swagger.v3.oas.models.media.StringSchema;
// OpenAPI: one documented response.
import io.swagger.v3.oas.models.responses.ApiResponse;
// OpenAPI: the set of documented responses of an endpoint.
import io.swagger.v3.oas.models.responses.ApiResponses;
// OpenAPI: one OAuth2 flow (URLs and scopes).
import io.swagger.v3.oas.models.security.OAuthFlow;
// OpenAPI: the OAuth2 flows an API supports.
import io.swagger.v3.oas.models.security.OAuthFlows;
// OpenAPI: the OAuth2 scopes of a flow.
import io.swagger.v3.oas.models.security.Scopes;
// OpenAPI: says which security scheme an endpoint needs.
import io.swagger.v3.oas.models.security.SecurityRequirement;
// OpenAPI: describes how clients authenticate (here OAuth2).
import io.swagger.v3.oas.models.security.SecurityScheme;
// springdoc generates the OpenAPI document from our controllers; a customizer lets us post-process it.
import org.springdoc.core.customizers.OpenApiCustomizer;
// springdoc: global settings of the API documentation generator.
import org.springdoc.core.utils.SpringDocUtils;
// Spring: method result is managed as a bean.
import org.springframework.context.annotation.Bean;
// Spring: class that defines beans.
import org.springframework.context.annotation.Configuration;

// JDK: collection without duplicates.
import java.util.Set;

/**
 * OpenAPI description of the API (BON-02), served at {@code /v3/api-docs} with Swagger UI at
 * {@code /swagger-ui.html}. Swagger UI signs in through Keycloak with Authorization Code + PKCE as the public client
 * {@code task-manager-swagger} (see {@code springdoc.swagger-ui.oauth} in application.yml).
 *
 * <p>Error responses are added here from the API contract's rules rather than by annotating every handler method, so
 * the controllers stay readable and every operation documents the same RFC 9457 body.
 */
@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

    // Name under which the OAuth2 login is declared; operations refer to it.
    static final String SECURITY_SCHEME = "keycloak";
    // Name of the shared error schema in the document.
    private static final String PROBLEM_SCHEMA = "Problem";
    // Content type of every error response.
    private static final String PROBLEM_MEDIA_TYPE = "application/problem+json";

    /** Operations that ask Keycloak for the assignee list and so may answer 503. */
    private static final Set<String> KEYCLOAK_OPERATIONS =
            Set.of("POST /api/tasks", "PUT /api/tasks/{id}", "GET /api/users/assignees");
    /** Operations that may answer 409 (stale version or a transition the state machine refuses). */
    private static final Set<String> CONFLICT_OPERATIONS =
            Set.of("PUT /api/tasks/{id}", "PATCH /api/tasks/{id}/status");

    // Static initialiser: runs once when the class is loaded.
    static {
        // The caller comes from the access token through an argument resolver; it is not a request parameter.
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(Caller.class);
    }

    // The top-level description: title, version and how to log in.
    @Bean
    OpenAPI openApi(SecurityProperties security) {
        // Keycloak's OIDC endpoints all live under this base URL (the public one, because the browser calls them).
        String oidc = security.issuerUri() + "/protocol/openid-connect";
        return new OpenAPI()
                .info(new Info()
                        .title("Northwind Task Manager API")
                        .version("v1")
                        .description("Assign and track team tasks. Every /api operation needs a Keycloak access "
                                + "token; errors are RFC 9457 problem details."))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME, new SecurityScheme()
                                // OAuth2 with the browser-based Authorization Code flow (PKCE is configured in application.yml).
                                .type(SecurityScheme.Type.OAUTH2)
                                .description("Keycloak realm northwind, Authorization Code with PKCE")
                                .flows(new OAuthFlows().authorizationCode(new OAuthFlow()
                                        // Where Swagger UI sends the user to log in.
                                        .authorizationUrl(oidc + "/auth")
                                        // Where Swagger UI exchanges the code for a token.
                                        .tokenUrl(oidc + "/token")
                                        .scopes(new Scopes().addString("openid", "Sign in with OpenID Connect")))))
                        .addSchemas(PROBLEM_SCHEMA, problemSchema()))
                // Every operation requires the scheme above unless stated otherwise.
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME));
    }

    // Runs after springdoc has scanned the controllers and adds the error responses to every operation.
    @Bean
    OpenApiCustomizer problemResponses() {
        // For every path and HTTP method: key looks like "PUT /api/tasks/{id}".
        return openApi -> openApi.getPaths().forEach((path, item) ->
                item.readOperationsMap().forEach((method, operation) ->
                        addProblemResponses(method + " " + path, path, operation)));
    }

    private static void addProblemResponses(String key, String path, Operation operation) {
        ApiResponses responses = operation.getResponses();
        // 400 is possible only when the operation reads a body or parameters.
        boolean hasInput = operation.getRequestBody() != null
                || (operation.getParameters() != null && !operation.getParameters().isEmpty());
        if (hasInput) {
            add(responses, 400, "Invalid body or parameters (validation-error, with field errors)");
        }
        // Every /api operation needs a token.
        add(responses, 401, "Missing, invalid or expired access token (unauthenticated)");
        add(responses, 403, "The caller's role may not use this operation (forbidden)");
        // Operations on a single task can answer 404.
        if (path.contains("{id}")) {
            add(responses, 404, "Task missing, or not assigned to the calling assignee (not-found)");
        }
        if (CONFLICT_OPERATIONS.contains(key)) {
            add(responses, 409, "Stale version (concurrent-modification) or status change not allowed "
                    + "(invalid-status-transition)");
        }
        if (KEYCLOAK_OPERATIONS.contains(key)) {
            add(responses, 503, "Keycloak Admin API unavailable (keycloak-unavailable)");
        }
        // The catch-all.
        add(responses, 500, "Unexpected error (internal-error, with correlationId)");
    }

    // Adds one error response unless the operation already declares that status (putIfAbsent).
    private static void add(ApiResponses responses, int status, String description) {
        responses.putIfAbsent(String.valueOf(status), new ApiResponse()
                .description(description)
                .content(new Content().addMediaType(PROBLEM_MEDIA_TYPE, new MediaType()
                        .schema(new Schema<>().$ref("#/components/schemas/" + PROBLEM_SCHEMA)))));
    }

    // Builds the JSON schema of the error body by hand, mirroring what GlobalExceptionHandler produces.
    @SuppressWarnings("rawtypes")
    private static Schema problemSchema() {
        // One entry of the "errors" array.
        ObjectSchema fieldError = new ObjectSchema();
        fieldError.addProperty("field", new StringSchema());
        fieldError.addProperty("message", new StringSchema());
        // The whole error object.
        ObjectSchema problem = new ObjectSchema();
        problem.description("RFC 9457 problem details. Extra members: errors (400), currentStatus and "
                + "allowedTransitions (invalid-status-transition), correlationId (500).");
        problem.addProperty("type", new StringSchema().format("uri")
                .example("https://northwind.example/problems/validation-error"));
        problem.addProperty("title", new StringSchema());
        problem.addProperty("status", new IntegerSchema());
        problem.addProperty("detail", new StringSchema());
        problem.addProperty("instance", new StringSchema().format("uri-reference"));
        problem.addProperty("errors", new ArraySchema().items(fieldError));
        problem.addProperty("currentStatus", new StringSchema());
        problem.addProperty("allowedTransitions", new ArraySchema().items(new StringSchema()));
        problem.addProperty("correlationId", new StringSchema());
        return problem;
    }
}
