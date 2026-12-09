# Research notes: version and standards verification

Researched on 2026-12-09. Every link below was opened during this research session. Anything not confirmed from an official source is marked **unverified**.

> **Decision note (2026-12-09):** the product owner chose to follow the assignment's specification exactly:
> **Spring Boot 3.5.16** (with the matching springdoc 2.x line and Boot-managed Testcontainers) and
> **angular-oauth2-oidc 22.0.2**. The Boot 4.2 / angular-auth-oidc-client recommendations below are kept as analysis
> only; see ADR-014 and ADR-015 in [decisions.md](decisions.md). Upgrading to Boot 4.2 is README future work.

## 1. Summary of decisions

| # | Decision | Planned | Verified current value | Verdict | Source |
|---|---|---|---|---|---|
| 1 | Backend framework | Spring Boot 3.5.x / Java 21 | 3.5.x OSS support **ended 2026-06-30** (commercial support only, until 2032-06-30). Last OSS tag is v3.5.16. Current lines: **4.2.0** (released 2026-11-19, OSS until 2027-12-31), 4.1.3 (OSS until 2027-07-31), 4.0.10 (OSS until 2026-12-31). | **CHANGE** to Boot **4.2.0** on Java 21 | [generations API](https://api.spring.io/projects/spring-boot/generations), [releases](https://api.github.com/repos/spring-projects/spring-boot/releases?per_page=30), [tags](https://api.github.com/repos/spring-projects/spring-boot/tags?per_page=60) |
| 2 | Frontend | Angular latest stable | **Angular 22.3.2** (`@angular/cli` 22.3.0). Node `^22.22.3 \|\| ^24.15.0 \|\| >=26.0.0`. TypeScript `>=6.0.0 <6.1.0`. New projects use Vitest by default. | CONFIRMED (Angular 22, Node 24 ≥ 24.15) | [versions](https://angular.dev/reference/versions), [releases](https://angular.dev/reference/releases), [testing](https://angular.dev/guide/testing), [npm @angular/core](https://registry.npmjs.org/@angular/core/latest) |
| 3 | OIDC library | not fixed | `angular-auth-oidc-client` 22.0.3 (2026-11-16); `angular-oauth2-oidc` 22.0.2 (2026-06-26); `keycloak-angular` 22.0.0 (2026-06-15) with `keycloak-js` 26.2.5 | **CHOOSE `angular-auth-oidc-client`** | see §1.3 |
| 4 | Identity provider | Keycloak 26.x, `start-dev --import-realm` | **26.8.2** (quay tag updated 2026-12-07; rebuild `26.8.2-4`) | CONFIRMED | [quay tags API](https://quay.io/api/v1/repository/keycloak/keycloak/tag/?limit=30&onlyActiveTags=true), [downloads](https://www.keycloak.org/downloads) |
| 5 | API documentation | springdoc-openapi | **3.2.1** (built on Boot 4.2.0). 2.10.1 is the 3.5.x line. | CHANGE to 3.2.1 (follows #1) | [springdoc.org](https://springdoc.org/), [releases](https://api.github.com/repos/springdoc/springdoc-openapi/releases?per_page=10) |
| 6 | Integration tests | Testcontainers + `@ServiceConnection` | **2.0.5** (2026-04-20). Boot 4.2.0 manages 2.0.5. Artifacts renamed: `testcontainers-postgresql`, `testcontainers-junit-jupiter`. | CONFIRMED (use TC 2 names) | [TC releases](https://api.github.com/repos/testcontainers/testcontainers-java/releases?per_page=5), [Boot TC docs](https://docs.spring.io/spring-boot/reference/testing/testcontainers.html) |
| 7 | E2E and API tests | Playwright | **1.65.2** (2026-12-01) | CONFIRMED | [npm @playwright/test](https://registry.npmjs.org/@playwright/test), [auth docs](https://playwright.dev/docs/auth) |
| 8 | Container images | see §2 | All tags in §2 exist on Docker Hub or quay.io | CONFIRMED (Maven 3.10.2 also exists. Keeping 3.9.16 as planned.) | §2 |
| 9 | Compose startup ordering | `depends_on: condition: service_healthy`, `up --wait` | Both are documented | CONFIRMED | [workload spec](https://docs.docker.com/reference/compose-file/workload-spec/), [compose up](https://docs.docker.com/reference/cli/docker/compose/up/) |

### 1.1 Moving from Spring Boot 3.5 to 4.2 (decision 1)
- **Why change:** As of today, 3.5.x gets fixes only through paid support. 4.0.x leaves OSS support on 2026-12-31. 4.2.x has the longest OSS window, and springdoc 3.2.1, spring-addons 9.8.0 and the JHipster sample all already build on 4.2.0. Boot 4 requires Java 17 or later, so Java 21 is fine. ([migration guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide))
- **What this changes in our build:** These come from the [Boot 4.0 migration guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide).
  - The web starter is now `spring-boot-starter-webmvc` (test: `spring-boot-starter-webmvc-test`). `spring-boot-starter-web` is deprecated.
  - The resource server starter is now `spring-boot-starter-security-oauth2-resource-server` (test: `spring-boot-starter-security-oauth2-resource-server-test`).
  - `spring-boot-starter-security-test` is needed for `@WithMockUser`. Use `jwt()` from spring-security-test for JWT tests.
  - Flyway needs `spring-boot-starter-flyway` (test: `spring-boot-starter-flyway-test`). The Flyway library alone is no longer auto-configured.
  - **Jackson 3:** packages and group IDs move to `tools.jackson.*`, except annotations, which stay `com.fasterxml.jackson.annotation`. `@JsonComponent` becomes `@JacksonComponent`. The auto-configured bean is `JsonMapper`. Boot 4.2.0 manages `jackson-databind` 3.1.8.
  - `@MockBean`/`@SpyBean` are removed. Use `@MockitoBean`/`@MockitoSpyBean`.
  - `@SpringBootTest` no longer configures MockMvc. Add `@AutoConfigureMockMvc`. `TestRestTemplate` needs `@AutoConfigureTestRestTemplate`, or use `RestTestClient`.
  - **Testcontainers 2:** use `org.testcontainers:testcontainers-postgresql` with class `org.testcontainers.postgresql.PostgreSQLContainer`, and `testcontainers-junit-jupiter`. ([Boot TC docs](https://docs.spring.io/spring-boot/reference/testing/testcontainers.html))
  - Versions managed by Boot 4.2.0: Spring Security 7.2.0, Spring Framework 7.1.0, Hibernate 7.4.15.Final, Flyway 12.11.0, PostgreSQL JDBC 42.7.14, JUnit Jupiter 6.1.3, Mockito 5.24.0. ([coordinates](https://docs.spring.io/spring-boot/appendix/dependency-versions/coordinates.html))
  - **Resource server:** the configuration properties are unchanged (`issuer-uri`, `jwk-set-uri`, `audiences`). If both `issuer-uri` and `jwk-set-uri` are set, Spring Security does not contact the issuer at startup but still validates `iss`. Keycloak roles live in the nested `realm_access.roles` claim, so we still need our own `JwtAuthenticationConverter`. ([Security JWT docs](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html))
  - Add `spring-boot-properties-migrator` (runtime scope) temporarily to catch renamed properties. ([upgrading](https://docs.spring.io/spring-boot/upgrading.html))

### 1.2 Angular (decision 2)
- The latest major is 22 (Active from 2026-06-03, LTS until 2028-06). Angular 21 is LTS until 2027-06.
- Node 24 is supported, but only from **24.15.0**. `node:24.23.0-alpine` meets that.
- **TypeScript pitfall:** the npm `latest` TypeScript is **7.0.2**, but Angular 22 requires `>=6.0.0 <6.1.0`. Pin `typescript` to `~6.0.3`.
- New CLI projects include `vitest` and `jsdom` by default, using the builder `@angular/build:unit-test`.

### 1.3 OIDC library comparison (decision 3)

| | angular-auth-oidc-client | angular-oauth2-oidc | keycloak-angular + keycloak-js |
|---|---|---|---|
| Latest version (date) | 22.0.3 (2026-11-16) | 22.0.2 (2026-06-26) | 22.0.0 (2026-06-15) + keycloak-js 26.2.5 (2026-10-27) |
| Peer dependency | `@angular/core >=20.0.0` (Angular 22 is in range) | `@angular/core >=22.0.0` | `@angular/core ^22`, `keycloak-js ^18 … ^26` |
| GitHub stars | ~1.2k | ~2.0k | ~0.86k |
| Release pace | Monthly in 2026 (Sep, Oct, Nov) | Last release June 2026 | Last release June 2026. Only the latest Angular major gets support. |
| Code flow + PKCE | Yes. OpenID Foundation certified (RP). | Yes ("prepared for OAuth 2.1") | Not stated in the keycloak-angular README. keycloak-js PKCE options were **unverified** in this session. |
| Refresh-token renewal | `silentRenew` + `useRefreshToken`. Suppress the `offline_access` warning with `disableRefreshTokenOfflineAccessScopeWarning: true`. | `setupAutomaticSilentRefresh()`. The docs say `offline_access` is needed. | `withAutoRefreshToken` feature |
| Storage | `sessionStorage` by default (`DefaultSessionStorageService`). Swappable via `AbstractSecurityStorage`, so an in-memory store is possible. | `sessionStorage` by default. Custom storage was not described on the pages read. | Tokens kept in memory by keycloak-js (**unverified**) |
| Logout with `id_token_hint` | `logoff()`. The docs state that POST logout sends `id_token_hint`, `client_id` and `post_logout_redirect_uri`; for GET the docs only imply it. `logoffAndRevokeTokens()` also exists. | `logOut()` and `revokeTokenAndLogout()`. `id_token_hint` is not mentioned on the README. | Not verified |

**Recommendation: `angular-auth-oidc-client` 22.0.3.**
- It is the most actively maintained of the three: three releases since September, the latest on 2026-11-16.
- It is OpenID-certified, so it is not tied to Keycloak, and it supports PKCE and refresh-token rotation.
- Storage is pluggable, so we can choose between the `sessionStorage` default and in-memory.
- Logout is documented, including revocation.

Notes:
- Do not request `offline_access`. In Keycloak that scope issues offline tokens, which is **unverified** in this session but is standard Keycloak behaviour.
- Fallback: `angular-oauth2-oidc` 22.0.2.
- Sources: [npm aaoc](https://registry.npmjs.org/angular-auth-oidc-client), [repo](https://github.com/damienbod/angular-auth-oidc-client), [storage](https://angular-auth-oidc-client.com/docs/documentation/custom-storage), [logout](https://angular-auth-oidc-client.com/docs/documentation/login-logout); [npm ao2o](https://registry.npmjs.org/angular-oauth2-oidc), [repo](https://github.com/manfredsteyer/angular-oauth2-oidc), [refresh](https://manfredsteyer.github.io/angular-oauth2-oidc/docs/additional-documentation/refreshing-a-token.html); [npm keycloak-angular](https://registry.npmjs.org/keycloak-angular), [repo](https://github.com/mauriciovigolo/keycloak-angular), [npm keycloak-js](https://registry.npmjs.org/keycloak-js).

### 1.4 Keycloak details (decision 4)
- **Hostname v2:**
  - `KC_HOSTNAME=http://localhost:8080` is a full URL, so it fixes the frontend scheme, host and port.
  - `KC_HOSTNAME_BACKCHANNEL_DYNAMIC=true` (default false) resolves the *backchannel* URLs (token, userinfo and so on) from the request headers. It requires `hostname` to be a full URL. ([hostname](https://www.keycloak.org/server/hostname), [all-config](https://www.keycloak.org/server/all-config?q=hostname))
  - The docs do **not** say explicitly that `iss` stays on the frontend URL when the request arrives on `keycloak:8080`. This is **unverified**. Check it at runtime with `KC_HOSTNAME_DEBUG=true`, which serves `/realms/master/hostname-debug`, and by decoding a token.
  - Our design does not depend on this: the backend sets `issuer-uri: http://localhost:8080/realms/<realm>` and `jwk-set-uri: http://keycloak:8080/realms/<realm>/protocol/openid-connect/certs`. Discovery is never fetched, and `iss` is still validated.
- **Health:**
  - Endpoints `/health/ready`, `/health/live` and `/health/started` are served on management port **9000**. Enable them with `KC_HEALTH_ENABLED=true`.
  - The image has no package manager and is hardened, and the docs give a bash `/dev/tcp` healthcheck (used in §3).
  - The JHipster sample sets `KC_HEALTH_ENABLED=true` with `start-dev`. ([health](https://www.keycloak.org/observability/health), [containers](https://www.keycloak.org/server/containers))
- **Realm import:**
  - `--import-realm` reads only regular `*.json` files in `/opt/keycloak/data/import` and ignores subdirectories.
  - The file name must be `<realm>-realm.json`.
  - An existing realm is **skipped**, not overwritten. ([importExport](https://www.keycloak.org/server/importExport))
- **Database:**
  - Set `KC_DB=postgres` plus either `KC_DB_URL` (`jdbc:postgresql://host/db`, which overrides the host, port and database options) or `KC_DB_URL_HOST`, `KC_DB_USERNAME` and `KC_DB_PASSWORD`.
  - Supported PostgreSQL versions are 14–18 (tested on 18). ([db](https://www.keycloak.org/server/db))
- **Realm JSON keys verified in Keycloak source:**
  - [OIDCConfigAttributes](https://raw.githubusercontent.com/keycloak/keycloak/main/server-spi-private/src/main/java/org/keycloak/protocol/oidc/OIDCConfigAttributes.java): `"pkce.code.challenge.method"` (value `"S256"`), `"post.logout.redirect.uris"`, `"use.refresh.tokens"`.
  - [AudienceProtocolMapper](https://raw.githubusercontent.com/keycloak/keycloak/main/services/src/main/java/org/keycloak/protocol/oidc/mappers/AudienceProtocolMapper.java): `"protocolMapper": "oidc-audience-mapper"`, config `"included.client.audience"`.
  - [OIDCAttributeMapperHelper](https://raw.githubusercontent.com/keycloak/keycloak/main/services/src/main/java/org/keycloak/protocol/oidc/mappers/OIDCAttributeMapperHelper.java): `"access.token.claim"`, `"id.token.claim"`, `"introspection.token.claim"`.
  - Service-account role: add a `users[]` entry with `"serviceAccountClientId": "<client>"` and `"clientRoles": {"realm-management": ["view-users"]}`. These are field names of [UserRepresentation](https://raw.githubusercontent.com/keycloak/keycloak/main/core/src/main/java/org/keycloak/representations/idm/UserRepresentation.java). The exact import shape was not shown in the docs, so **verify by exporting the realm once**. `view-users` is a composite that includes `query-users` and `query-groups`.
  - Client flags: `standardFlowEnabled`, `implicitFlowEnabled`, `directAccessGrantsEnabled`, `serviceAccountsEnabled`, `webOrigins` ([ClientRepresentation](https://raw.githubusercontent.com/keycloak/keycloak/main/core/src/main/java/org/keycloak/representations/idm/ClientRepresentation.java)).
  - Realm-level refresh-token rotation: `revokeRefreshToken`, `refreshTokenMaxReuse` ([RealmRepresentation](https://raw.githubusercontent.com/keycloak/keycloak/main/core/src/main/java/org/keycloak/representations/idm/RealmRepresentation.java)).

### 1.5 springdoc OAuth with PKCE (decision 5)
- The springdoc compatibility matrix maps Boot 4.0.x → springdoc 3.0.x, 4.1.x → 3.1.x–3.2.x, and 4.2.x → **3.2.1**.
- Properties, as documented in camelCase:
  - `springdoc.swagger-ui.oauth.clientId`
  - `springdoc.swagger-ui.oauth.usePkceWithAuthorizationCodeGrant` (default false)
  - `springdoc.swagger-ui.oauth.scopes`
  - `springdoc.swagger-ui.persistAuthorization`
- Spring relaxed binding should accept `use-pkce-with-authorization-code-grant`. That is **unverified** for this map-style property, so use the documented camelCase.
- Never set `clientSecret`.
- Register a separate public client `swagger-ui` in Keycloak, or reuse the SPA client and add the Swagger redirect URI exactly (`…/swagger-ui/oauth2-redirect.html`). The exact redirect path is **unverified**.

## 2. Pinned versions

| Component | Exact pin | Verified at |
|---|---|---|
| Spring Boot parent | `4.2.0` | [GitHub releases API](https://api.github.com/repos/spring-projects/spring-boot/releases?per_page=30) |
| Java | 21 (Temurin `21.0.13.1_2`) | [Hub tag](https://hub.docker.com/v2/repositories/library/eclipse-temurin/tags/21.0.13.1_2-jre-alpine) |
| springdoc-openapi-starter-webmvc-ui | `3.2.1` | [springdoc releases](https://api.github.com/repos/springdoc/springdoc-openapi/releases?per_page=10) |
| Testcontainers | `2.0.5` (managed by Boot BOM) | [coordinates](https://docs.spring.io/spring-boot/appendix/dependency-versions/coordinates.html) |
| Angular / CLI | `22.3.2` / `22.3.0` | [npm core](https://registry.npmjs.org/@angular/core/latest), [npm cli](https://registry.npmjs.org/@angular/cli/latest) |
| TypeScript | `~6.0.3` (not 7.x) | [angular versions](https://angular.dev/reference/versions), [npm typescript](https://registry.npmjs.org/typescript) |
| angular-auth-oidc-client | `22.0.3` | [npm](https://registry.npmjs.org/angular-auth-oidc-client) |
| @playwright/test | `1.65.2` | [npm](https://registry.npmjs.org/@playwright/test) |
| Keycloak image | `quay.io/keycloak/keycloak:26.8.2` | [quay API](https://quay.io/api/v1/repository/keycloak/keycloak/tag/?limit=30&onlyActiveTags=true) |
| Postgres | `postgres:17.12-alpine` (18.7-alpine also exists) | [Hub tag](https://hub.docker.com/v2/repositories/library/postgres/tags/17.12-alpine) |
| nginx (stable) | `nginx:1.30.8-alpine` (same digest as `stable-alpine`) or `nginxinc/nginx-unprivileged:1.30.6-alpine` (that repo's current `stable-alpine`; it has no 1.30.8 yet) | [nginx](https://hub.docker.com/v2/repositories/library/nginx/tags/1.30.8-alpine), [unprivileged](https://hub.docker.com/v2/repositories/nginxinc/nginx-unprivileged/tags/1.30.6-alpine) |
| Runtime JRE | `eclipse-temurin:21.0.13.1_2-jre-alpine` (floating: `21-jre-alpine`) | [Hub tag](https://hub.docker.com/v2/repositories/library/eclipse-temurin/tags/21.0.13.1_2-jre-alpine) |
| Maven build | `maven:3.9.16-eclipse-temurin-21` | [Hub tag](https://hub.docker.com/v2/repositories/library/maven/tags/3.9.16-eclipse-temurin-21) |
| Node build | `node:24.23.0-alpine` | [Hub tag](https://hub.docker.com/v2/repositories/library/node/tags/24.23.0-alpine) |

## 3. Pitfalls and how we solve them

1. **Issuer mismatch.** The browser gets tokens from `http://localhost:8080`, so `iss` is `http://localhost:8080/realms/<realm>`, but the backend reaches Keycloak as `keycloak:8080`. With only `issuer-uri: http://keycloak:8080/...`, `iss` validation fails. With `issuer-uri: http://localhost:8080/...`, discovery fails inside the container.
   - **Fix:** set both `issuer-uri=http://localhost:8080/realms/<realm>` and `jwk-set-uri=http://keycloak:8080/realms/<realm>/protocol/openid-connect/certs`. No discovery happens and `iss` is still checked.
   - Keep `KC_HOSTNAME=http://localhost:8080` and `KC_HOSTNAME_BACKCHANNEL_DYNAMIC=true` so that any backchannel call made by the backend, such as the admin API for `view-users`, gets `keycloak:8080` URLs.
   - Also set `audiences=<api-client-id>` and add an `oidc-audience-mapper` on the SPA client.
2. **Realm import is skipped once the realm exists.** If Keycloak uses Postgres with a persistent volume, edits to the JSON file are ignored after the first boot.
   - Document `docker compose down -v` for a clean re-import.
   - Name the file `northwind-realm.json`, matching the `<realm>-realm.json` rule.
3. **PKCE enforcement.**
   - On the SPA client, set `publicClient: true` and `attributes."pkce.code.challenge.method": "S256"`.
   - Disable the other grants: `implicitFlowEnabled: false` and `directAccessGrantsEnabled: false` (no ROPC).
   - List exact `redirectUris`, with no `/*` wildcards, plus exact `post.logout.redirect.uris` and explicit `webOrigins`.
   - The official Keycloak SPA quickstart uses `directAccessGrantsEnabled: true` and `http://localhost:8080/*`. Do not copy that.
4. **Token storage.**
   - The library default is `sessionStorage`, which survives a reload and is per tab. It is readable by XSS, so we also need a strict CSP and no `innerHTML`.
   - An in-memory `AbstractSecurityStorage` is the stricter option, but every reload then needs an SSO round-trip.
   - Refresh-token rotation for public clients is required by RFC 9700 §2.2.2: set `revokeRefreshToken: true` and `refreshTokenMaxReuse: 0`.
   - ASVS V10.1.1 prefers a BFF. Our public SPA client is a documented trade-off (see §6).
5. **Keycloak healthcheck without curl.** Compose `CMD-SHELL` runs `/bin/sh`, so call bash explicitly:
   ```yaml
   healthcheck:
     test: ["CMD", "bash", "-c", "{ printf 'HEAD /health/ready HTTP/1.0\\r\\n\\r\\n' >&0; grep 'HTTP/1.0 200'; } 0<>/dev/tcp/localhost/9000"]
     interval: 5s
     timeout: 5s
     retries: 60
     start_period: 20s
   ```
   - The command is from the Keycloak health guide. It needs `KC_HEALTH_ENABLED=true`. The `\\r\\n` escaping inside YAML is **unverified**, so test it.
   - The JHipster sample uses an equivalent script that greps `"UP"` from `GET /health/ready`.
6. **Playwright `storageState` does not save `sessionStorage`.** The docs say there is no API to persist it.
   - Workaround: in the setup project, log in through the real Keycloak form (PKCE).
   - Save it with `page.evaluate(() => JSON.stringify(sessionStorage))` and write the result to `playwright/.auth/<role>.json`.
   - Restore it with `context.addInitScript(storage => { if (location.hostname === 'localhost') for (const [k,v] of Object.entries(storage)) sessionStorage.setItem(k,v); }, data)`.
   - Use one setup login per role (`assigner`, `assignee`).
   - For API tests, extract the access token from the saved session data and send it as `Authorization: Bearer`. No password grant is needed.
7. **Angular, Node and TypeScript versions.** Angular 22 rejects Node 24 below 24.15.0 and TypeScript 7.x. Pin `node:24.23.0-alpine` and `typescript ~6.0.3`.
8. **Boot 4 test breakage.** Missing `@AutoConfigureMockMvc`, removed `@MockBean`, Testcontainers 1.x coordinates and Jackson 2 imports. See §1.1.
9. **Startup order.**
   - Use `depends_on: { keycloak: { condition: service_healthy }, db: { condition: service_healthy } }` for the backend. Postgres can use `pg_isready`.
   - The backend does not contact Keycloak at startup when `jwk-set-uri` is set, but ordering still helps the E2E tests.
   - CI runs `docker compose up --build --wait --wait-timeout 300`.

## 4. Standards

**RFC 9700 – OAuth 2.0 Security BCP (Jan 2025)** ([link](https://www.rfc-editor.org/rfc/rfc9700.html))
- Public clients MUST use PKCE (§2.1.1). The implicit grant SHOULD NOT be used (§2.1.2). ROPC MUST NOT be used (§2.4). So the SPA client runs code flow with S256 only, and Playwright never uses the password grant.
- Redirect URIs MUST use exact string matching (§2.1), so the realm JSON contains no wildcards.
- Refresh tokens for public clients MUST be sender-constrained or rotated (§2.2.2), so we enable Keycloak refresh-token revocation (rotation).
- Access tokens SHOULD be audience-restricted (§2.3), so we use an audience mapper and the backend's `audiences` check.

**RFC 7636 – PKCE (Sep 2015)** ([link](https://www.rfc-editor.org/rfc/rfc7636.html))
- The `code_verifier` is 43–128 characters with at least 256 bits of entropy. Clients able to use S256 MUST use it, and must not fall back to `plain`.
- It protects against interception of the authorization code. Keycloak enforces this through `pkce.code.challenge.method=S256`.

**RFC 9457 – Problem Details (Jul 2023, obsoletes RFC 7807)** ([link](https://www.rfc-editor.org/rfc/rfc9457.html))
- Errors use `application/problem+json` with the members `type`, `title`, `status`, `detail` and `instance`.
- We enable Spring `ProblemDetail` for 400/403/404/409, with uniform bodies for 401/403 that do not leak object existence (BOLA).

**OWASP ASVS 5.0.0 (30 May 2025)** ([site](https://asvs.owasp.org/), [CSV v5.0.0](https://github.com/OWASP/ASVS/raw/v5.0.0/5.0/docs_en/OWASP_Application_Security_Verification_Standard_5.0.0_en.csv))
- V8.2.1 and V8.2.2 (L1), V8.3.1 (L1), V8.2.3 (L2): function-level and data-level authorization, enforced server-side. An assignee may only see and update their own tasks.
- V9.1.1–V9.1.3 and V9.2.1 (L1), V9.2.3 and V10.3.1 (L2): check the signature, the algorithm allowlist, keys from a trusted JWKS, `exp`/`nbf`, and the audience. V10.3.3 (L2): identify the user by `sub` (plus `iss`).
- V10.4.1 and V10.4.4 (L1), V10.4.5 (L1), V10.4.6 (L2), V10.4.8 (L2): exact redirect URIs, only the grants each client needs, refresh-replay protection, PKCE, and an absolute refresh-token expiry. These are realm settings.
- V2.2.1 and V2.2.2 (L1): positive input validation at the service layer (Bean Validation). V10.1.1 (L2) recommends a BFF; see §6.

**OWASP API Security Top 10 2023** ([link](https://api-security.owasp.org/editions/2023/en/0x11-t10))
- API1 BOLA: every `/tasks/{id}` lookup is checked against the caller's `sub`. Playwright tests cover cross-user access.
- API5 BFLA: only `assigner` may create, assign or delete tasks. Check this with `@PreAuthorize` and test it with the `assignee` token.
- API3 BOPLA: use DTOs with an explicit writable field list. An assignee may change only `status`, so no mass assignment.
- API4: paginate with a maximum page size, limit request size and string lengths, and optionally rate-limit.

**Fett, Küsters, Schmitz – "A Comprehensive Formal Security Analysis of OAuth 2.0", ACM CCS 2016.**
- Sources: [arXiv:1601.01229](https://arxiv.org/abs/1601.01229). The ACM DOI [10.1145/2976749.2978385](https://doi.org/10.1145/2976749.2978385) resolves to dl.acm.org, but that page returned 403, so the DOI landing page is **unverified**. arXiv states that an abridged version appears in CCS 2016.
- Summary: the paper gives the first broad formal analysis of OAuth 2.0 in an expressive web model, across all grant types. The proof work uncovered four practical attacks that also affect OIDC. The authors fixed them and proved that the fixed protocol, together with best practices, achieves authorization, authentication and session integrity.
- For us this means the security guarantees hold only when the code is bound to the right client and session and redirects are tightly controlled. That is the reasoning behind PKCE, `state`, exact redirect matching and later RFC 9700.
- The individual attack names, such as the 307 redirect and IdP mix-up, were not read from the full text in this session.

## 5. Reference repositories (all opened; star counts and dates from the GitHub API on 2026-12-09)

| Repo | Stars | Last push | Pattern worth copying | Pitfall to avoid |
|---|---|---|---|---|
| [jhipster/jhipster-sample-app-oauth2](https://github.com/jhipster/jhipster-sample-app-oauth2) (generator: 22.5k★) | 56 | 2026-12-04 | Boot **4.2.0** parent; `keycloak.yml` with `start-dev --import-realm`, `./realm-config` mounted at `/opt/keycloak/data/import`, `KC_HEALTH_ENABLED`, bash `/dev/tcp` healthcheck script, pinned `26.8.2-3` | Confidential-client, session-based design (Spring `oauth2.client`). Uses `KC_DB=dev-file` and the `account` audience. Not a PKCE SPA. |
| [keycloak/keycloak-quickstarts](https://github.com/keycloak/keycloak-quickstarts) (`js/spa`, `spring/rest-authz-resource-server`) | 2.4k | 2026-11-12 | Official realm-import JSON; Playwright tests against real Keycloak; keycloak-js 26.2.5 | The SPA client has `directAccessGrantsEnabled: true` and wildcard `redirectUris`. The Spring sample uses UMA/policy enforcer, which is more than we need. |
| [ch4mpy/spring-addons](https://github.com/ch4mpy/spring-addons) | 673 | 2026-12-07 | Mapping `$.realm_access.roles` to authorities; `@WithJwt` tests that run the real converter; 9.8.0 on Boot 4.2.0 | Steers towards a BFF. An extra dependency could hide security config from reviewers, so copy the ideas rather than adding the dependency. |
| [Baeldung/spring-security-oauth](https://github.com/Baeldung/spring-security-oauth) | 2.0k | 2026-06-26 | Resource server and Keycloak modules as small, readable examples | The Angular clients are Angular 7, using the implicit and password flows. Do not copy them. |
| [ali-bouali/book-social-network](https://github.com/ali-bouali/book-social-network) | 1.1k | 2024-09-10 | Angular + Spring + Keycloak + docker-compose layout with a `keycloak/realm` folder | Stale (Boot 3, no pushes since 2024). Library and versions not documented. |

## 6. Open questions
1. Public SPA client vs BFF: ASVS V10.1.1 (L2) prefers a BFF. Do we accept the public PKCE client, as in the requirements, and record it as a trade-off in `decisions.md`?
2. Confirm at runtime that `iss` stays `http://localhost:8080/...` when Keycloak is called on `keycloak:8080` with backchannel dynamic enabled. Use `KC_HOSTNAME_DEBUG=true`.
3. Verify the service-account `clientRoles` import shape and the Swagger UI redirect path by running Keycloak once and exporting.
4. Postgres 17.12 vs 18.7: both are supported by Keycloak 26.8. We keep 17 as planned. Should we move to 18?
5. Plain `nginx:1.30.8-alpine` or `nginx-unprivileged:1.30.6-alpine`? The unprivileged image is better hardened but a patch behind.
6. Should `angular-auth-oidc-client` use the default `sessionStorage` or a custom in-memory storage?
