package com.northwind.taskmanager.common.openapi;

import com.northwind.taskmanager.security.Caller;
import com.northwind.taskmanager.security.SecurityProperties;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.OAuthFlows;
import io.swagger.v3.oas.models.security.Scopes;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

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

    static final String SECURITY_SCHEME = "keycloak";
    private static final String PROBLEM_SCHEMA = "Problem";
    private static final String PROBLEM_MEDIA_TYPE = "application/problem+json";

    /** Operations that ask Keycloak for the assignee list and so may answer 503. */
    private static final Set<String> KEYCLOAK_OPERATIONS =
            Set.of("POST /api/tasks", "PUT /api/tasks/{id}", "GET /api/users/assignees");
    /** Operations that may answer 409 (stale version or a transition the state machine refuses). */
    private static final Set<String> CONFLICT_OPERATIONS =
            Set.of("PUT /api/tasks/{id}", "PATCH /api/tasks/{id}/status");

    static {
        // The caller comes from the access token through an argument resolver; it is not a request parameter.
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(Caller.class);
    }

    @Bean
    OpenAPI openApi(SecurityProperties security) {
        String oidc = security.issuerUri() + "/protocol/openid-connect";
        return new OpenAPI()
                .info(new Info()
                        .title("Northwind Task Manager API")
                        .version("v1")
                        .description("Assign and track team tasks. Every /api operation needs a Keycloak access "
                                + "token; errors are RFC 9457 problem details."))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME, new SecurityScheme()
                                .type(SecurityScheme.Type.OAUTH2)
                                .description("Keycloak realm northwind, Authorization Code with PKCE")
                                .flows(new OAuthFlows().authorizationCode(new OAuthFlow()
                                        .authorizationUrl(oidc + "/auth")
                                        .tokenUrl(oidc + "/token")
                                        .scopes(new Scopes().addString("openid", "Sign in with OpenID Connect")))))
                        .addSchemas(PROBLEM_SCHEMA, problemSchema()))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME));
    }

    @Bean
    OpenApiCustomizer problemResponses() {
        return openApi -> openApi.getPaths().forEach((path, item) ->
                item.readOperationsMap().forEach((method, operation) ->
                        addProblemResponses(method + " " + path, path, operation)));
    }

    private static void addProblemResponses(String key, String path, Operation operation) {
        ApiResponses responses = operation.getResponses();
        boolean hasInput = operation.getRequestBody() != null
                || (operation.getParameters() != null && !operation.getParameters().isEmpty());
        if (hasInput) {
            add(responses, 400, "Invalid body or parameters (validation-error, with field errors)");
        }
        add(responses, 401, "Missing, invalid or expired access token (unauthenticated)");
        add(responses, 403, "The caller's role may not use this operation (forbidden)");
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
        add(responses, 500, "Unexpected error (internal-error, with correlationId)");
    }

    private static void add(ApiResponses responses, int status, String description) {
        responses.putIfAbsent(String.valueOf(status), new ApiResponse()
                .description(description)
                .content(new Content().addMediaType(PROBLEM_MEDIA_TYPE, new MediaType()
                        .schema(new Schema<>().$ref("#/components/schemas/" + PROBLEM_SCHEMA)))));
    }

    @SuppressWarnings("rawtypes")
    private static Schema problemSchema() {
        ObjectSchema fieldError = new ObjectSchema();
        fieldError.addProperty("field", new StringSchema());
        fieldError.addProperty("message", new StringSchema());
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
