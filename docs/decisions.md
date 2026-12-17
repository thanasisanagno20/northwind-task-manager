# Architecture decision records

Short ADRs: context → decision → alternatives → consequences. Status is *Accepted* unless noted.
Exact version numbers are pinned in the Dockerfiles, `pom.xml` and `package.json`.

## ADR-001 Modular monolith with one PostgreSQL instance
- **Context:** ~15 users, one team, two roles, a handful of entities.
- **Decision:** One Spring Boot service organized by feature packages; one Postgres instance hosting a separate
  database for Keycloak and for the app.
- **Alternatives:** Microservices; separate Postgres containers per database.
- **Consequences:** Simple to run and demo; no cache or message broker needed. It would stop being enough only at
  much larger scale or with independently deployed teams; the feature packages are the seams for a later split.

## ADR-002 Keycloak in dev mode with realm import at startup
- **Context:** The brief requires automatic realm configuration and a one-command start with no manual steps.
- **Decision:** `start-dev --import-realm` with `keycloak/northwind-realm.json` mounted at `/opt/keycloak/data/import`.
  Users get fixed ids so demo data can reference them. Keycloak stores its data in its own Postgres database.
- **Alternatives:** Production mode (`start`) — needs TLS and a real hostname; Terraform/kcadm scripts — extra moving parts.
- **Consequences:** Plain HTTP in a local demo; acceptable and listed as future work (see ADR-019 for the secrets and
  the TLS trade-off). Credentials are no longer committed (ADR-019).

## ADR-003 Fixed public issuer with Keycloak hostname v2 and explicit `iss` validation
- **Context:** Browser and backend reach Keycloak by different hostnames; tokens must carry one stable issuer.
- **Decision:** `KC_HOSTNAME=http://localhost:8080`, `KC_HOSTNAME_BACKCHANNEL_DYNAMIC=true`. Backend fetches JWKS from
  `http://keycloak:8080/...` and validates `iss` against the public issuer and `aud` against `task-manager-backend`.
- **Alternatives:** Add `keycloak` to the host's hosts file (manual step — rejected); `extra_hosts`/network aliases that
  make `localhost` resolve to Keycloak inside the backend (fragile); skipping issuer validation (insecure).
- **Consequences:** Works with zero manual steps; the public URL is one env variable to change for production.

## ADR-004 Authorization Code + PKCE public client, no password grant
- **Context:** SPAs cannot keep a secret. RFC 9700 deprecates the implicit and resource-owner password grants.
- **Decision:** Public client `task-manager-frontend`, standard flow only, PKCE S256 required, exact redirect URIs,
  direct access grants off. Automated tests log in through the real login page (Playwright) instead of using the password grant.
- **Alternatives:** BFF with a confidential client and session cookie (stronger token isolation, more components);
  password grant for tests (would weaken the realm).
- **Consequences:** Tokens live in the browser (sessionStorage); mitigated by CSP, short token lifetimes and
  `/api`-only interceptor. BFF is listed as future work.

## ADR-005 Two-layer authorization with 404 for foreign objects
- **Context:** The brief requires backend-enforced permissions; OWASP API1 (BOLA) and API5 (BFLA) are the top API risks.
- **Decision:** `@PreAuthorize` for role checks + service-level ownership check through one `findAccessible` method;
  the list query is scoped by caller id in the repository. Foreign/missing tasks → 404; forbidden operations → 403.
- **Alternatives:** UI-only hiding (rejected); 403 for foreign tasks (leaks existence of ids).
- **Consequences:** One code path to audit; parameterized tests cover every role × endpoint × ownership case.
- **Amendment (contract review):** role checks are enforced in the security filter chain by method + path, because
  method security runs after request-body binding and would let a malformed body turn a 403 into a 400.
  `@PreAuthorize` stays on services as defence in depth.

## ADR-006 Status state machine in the domain
- **Context:** Assignees have restricted transitions, assigners do not (A-02, A-03).
- **Decision:** `TaskStatus.canTransition(from, to, role)` as a pure function; invalid → 409 with a message naming the
  allowed targets. Same-status changes are rejected so history records only real changes.
- **Alternatives:** Spring State Machine (too heavy); rules in the controller (untestable, duplicated).
- **Consequences:** Exhaustively unit-tested; the frontend calls the same rules via the `allowedTransitions` field in task DTOs.

## ADR-007 Users mirrored from tokens and Keycloak Admin API
- **Context:** Tasks need assignee/creator names and the assigner needs a list of assignees.
- **Decision:** Upsert caller from JWT claims on each request; read users with role `assignee` from the Admin API (how: ADR-018) with a
  service account that has only `view-users`, cache briefly, upsert into `app_user`.
- **Alternatives:** Hard-coded user list (breaks when users change); calling Keycloak for every list row (slow, coupled).
- **Consequences:** Keycloak remains the source of truth; names may be up to one cache period stale.

## ADR-008 RFC 9457 Problem Details for all errors
- **Decision:** Spring's `ProblemDetail` with `type`, `title`, `status`, `detail`, `instance`, plus `errors[]`
  (`field`, `message`) for validation. The `type` URI (e.g. `…/problems/invalid-status-transition`) is the
  machine-readable error code; there is no separate `code` field.
- **Consequences:** One error shape for the frontend mapper and for API clients; no stack traces leak.

## ADR-009 Optimistic locking for task edits
- **Decision:** `@Version` column; the client sends the version it edited; mismatch → 409 "modified by someone else".
- **Alternatives:** Last write wins (silent data loss); pessimistic locks (unneeded at this scale).

## ADR-010 nginx serves the SPA and proxies the API
- **Decision:** The frontend container serves static files and proxies `/api`, `/v3/api-docs`, `/swagger-ui` to the backend.
- **Consequences:** Same origin for SPA and API → no CORS configuration; one place for security headers. The backend
  port is also published for Swagger convenience (documented).

## ADR-011 Flyway for schema, Java migration-free demo seed
- **Decision:** Versioned SQL migrations for schema; demo tasks inserted by a startup seeder enabled by
  `APP_SEED_DEMO_DATA=true` (default in compose) that runs only when the task table is empty, keyed to the fixed realm user ids.
- **Alternatives:** Flyway Java migration (couples seed data to schema history and to the test database).
- **Consequences:** Tests start with an empty database; the demo starts with realistic data.

## ADR-012 English UI and documentation
- **Decision:** English for UI, code, and docs (A-11).

## ADR-013 Merge strategy preserves small commits
- **Decision:** Feature branches merged with merge commits (no squash) so the graded history keeps each logical commit.

## ADR-014 Spring Boot version — *Accepted: Spring Boot 3.5.16 (as specified by the assignment)*
- **Decision (product owner, 2026-12-09):** follow the assignment's specification: Spring Boot 3.5.x, pinned to the
  last OSS release 3.5.16, Java 21, with the springdoc 2.x line that matches it and Boot-managed Testcontainers.
- **Recorded risk:** 3.5 is past its OSS support end date; upgrading to Spring Boot 4.2 is listed in README future work
  with the migration notes below.

Original analysis:
- **Context:** The brief fixed Spring Boot 3.5.x. Research (P1.1) found that 3.5 open-source support ended on
  2026-06-30 (last OSS release 3.5.16); 4.0 ends 2026-12-31; 4.2.0 (2026-11-19) is supported until 2027-12-31.
- **Proposal:** Spring Boot 4.2.0 on Java 21, springdoc-openapi 3.2.1, Testcontainers 2.0.5 (Boot-managed).
- **Alternatives:** Keep 3.5.16 as briefed (unsupported framework in a new project); 4.1.x (shorter support).
- **Consequences:** New starter names (`spring-boot-starter-webmvc`, `-security-oauth2-resource-server`, `-flyway`),
  Jackson 3 (`tools.jackson`), `@MockitoBean`, explicit `@AutoConfigureMockMvc`, Testcontainers 2 artifact names.

## ADR-015 Angular OIDC library — *Accepted: angular-oauth2-oidc 22.0.2 (as named by the assignment)*
- **Decision (product owner, 2026-12-09):** use the library the assignment proposes first, `angular-oauth2-oidc`
  (22.0.2, compatible with Angular 22): Authorization Code + PKCE, refresh-token renewal, `sessionStorage` storage,
  logout with `id_token_hint`. It is provider-neutral, so the SPA is not coupled to Keycloak.

Original analysis:
- **Context:** Angular 22.3 is current. Candidates checked against it: angular-auth-oidc-client 22.0.3 (2026-11-16),
  angular-oauth2-oidc 22.0.2 (2026-06-26), keycloak-angular 22.0.0 with keycloak-js 26.2.5.
- **Proposal:** angular-auth-oidc-client — OpenID-certified, provider-neutral, actively released, PKCE, refresh-token
  renewal, pluggable storage (sessionStorage default).
- **Alternatives:** angular-oauth2-oidc (named in the brief; fine but slower release cadence); keycloak-angular
  (couples the SPA to Keycloak, supports only the latest Angular major).

## ADR-016 Angular UI toolkit — *Accepted: Angular Material 22*
- **Decision:** Angular Material (accessible dialogs, form fields, tables, keyboard support out of the box).
- **Alternatives:** Plain SCSS (more custom accessibility work); Bootstrap (no Angular-native dialogs).

## ADR-017 Smaller research-driven choices — *Accepted*
- PostgreSQL stays on 17 (`postgres:17.12-alpine`) as the brief requires; 18 offers nothing this app needs.
- Frontend runtime image `nginxinc/nginx-unprivileged` (1.31.7-alpine, see ADR-020): non-root by design, as the brief requires.
- Tokens in `sessionStorage` (library default; survives a page reload, cleared on tab close), not localStorage.
- Public SPA client accepted as a trade-off versus a backend-for-frontend (OWASP ASVS 5.0 prefers BFF); mitigations in
  ADR-004, BFF listed as future work.
- TypeScript pinned to `~6.0.3` (Angular 22 rejects TypeScript 7).
- Realm import file naming (`<realm>-realm.json`) and the service-account role JSON are verified at runtime in P2.3.
## ADR-018 Listing assignees with a least-privilege service account — *Accepted: Option A (product owner, 2026-12-09)*
- **Context (verified at runtime, P2.3):** Keycloak 26.8 admin tokens need the `kc-admin-api` client scope (audience =
  admin API URL); added to `task-manager-backend`. With only `realm-management/view-users`, the service account can call
  `GET /users` and `GET /users/{id}/role-mappings/realm` (200) but **not** `GET /roles/assignee/users` (403): that endpoint
  also requires `view-realm`.
- **Option A (recommended): keep `view-users` only.** List realm users (`briefRepresentation=true`, `max` set) and keep
  those whose realm role mappings contain `assignee`: 1 + N admin calls (N ≈ 15), cached for 60 s.
- **Option B:** grant `view-realm` as well and call `GET /roles/assignee/users` (one call; the endpoint named in the
  brief), at the cost of letting the backend read realm configuration (roles, flows, identity-provider settings).
- **Option C:** model assignees as a Keycloak group whose members get the role; `GET /groups/{id}/members` works with
  `view-users`, but it adds a second concept users must maintain.
- **Decision:** Option A. The backend's service account keeps only `view-users`; it never gets `view-realm`.
- **Consequences:** least privilege holds, and no realm change is needed. The 1 + N calls are fine for a team of this
  size with a 60 s cache. A directory of thousands of users would need Option C, or a user-federation/event listener
  that keeps a local copy. Only direct realm-role mappings count; a role granted through a composite role or group is
  not seen. The listing is paginated (`app.keycloak.page-size` 100, `app.keycloak.max-users` 1000; a warning is
  logged if the ceiling truncates it).

## ADR-019 No committed secrets; dev-mode Keycloak and plain HTTP are conscious demo choices — *Accepted*
- **Context:** A review found plaintext credentials (user passwords, client secret, database passwords) in the realm
  file, `docker-compose.yml`, `application.yml` and `.env.example`, and demo helpers switched on by default. Passwords
  that must be sent as-is (database, client secret) cannot be stored hashed; user passwords are hashed by Keycloak when
  it imports them, but the import file itself held them in clear text.
- **Decision:**
  - A one-shot `secrets-init` service generates random values on the first start into a `secrets` volume and prints the
    demo logins to its log (`docker compose logs secrets-init`). Existing files are never overwritten.
  - PostgreSQL reads `POSTGRES_PASSWORD_FILE` and its init script reads files; Keycloak starts through a small wrapper
    that exports the secrets as environment variables for its own process (Keycloak 26 has no `_FILE` support) and
    substitutes `${ALICE_PASSWORD}`-style placeholders into the realm import, so Keycloak stores only hashes; the
    backend imports a configuration tree (`spring.config.import=configtree:/secrets/backend/`) and sees only its own two
    files. The repository contains no secret value.
  - The application defaults are safe: no default passwords (start-up fails without them), seed data and Swagger UI off.
    The demo stack enables them explicitly.
  - PostgreSQL is not published on the host; `docker-compose.dev.yml` adds the port for local development.
  - Containers: `no-new-privileges`, memory limits, `cap_drop: ALL` and read-only filesystems where they work.
- **Dev mode and HTTP:** Keycloak runs `start-dev` over plain HTTP on `localhost` because the brief requires one
  command and no manual steps; a TLS certificate would force a browser warning or a certificate import. Nothing leaves
  the machine (ports bind to 127.0.0.1). For production: `start` with a real hostname, TLS terminated at nginx, HSTS,
  updated redirect URIs/issuer/CSP, and a secrets manager instead of the generated volume.
- **Alternatives:** Docker `secrets:` from host files (needs a manual step before `up`); committing hashes of the demo
  passwords (still lets anyone log in with a known value); fixed demo passwords sent by email.
- **Consequences:** The generated files are world-readable inside the volume (needed by three different container
  users); the volume is reachable only from containers of this stack. Credentials are per installation; after
  `docker compose down -v` they are regenerated. Because values are random, automated tests that log in read them from
  the volume instead of using constants.

**Update 2026-12-17:** the assignment asks the README to list the test users and their passwords, so the four demo
users now have fixed passwords (`<name>-demo`), for local evaluation only. All other secrets remain random.

## ADR-020 Image vulnerability scan and security patches — *Accepted*
- **Context:** The first Trivy scan of the two application images (2026-12-13) found HIGH and CRITICAL vulnerabilities
  with published fixes: in nginx, in Alpine packages, in Tomcat, the PostgreSQL driver, Jackson and Spring Web MVC.
- **Decision:**
  - Both images were scanned with Trivy and every HIGH or CRITICAL finding with a fix was patched.
  - Both runtime images run `apk upgrade` while they are built. nginx moves from the 1.30 to the 1.31 line, because the
    image publisher had no tag with the fixed 1.30 release yet.
  - `pom.xml` overrides the Tomcat, PostgreSQL driver and Jackson versions of Spring Boot 3.5.16.
  - Two Spring Web MVC findings are accepted: the fix the scanner knows needs Spring Boot 4, and they
    concern XSLT views and Server-Sent Events, which this REST API does not use.
- **Consequences:** `apk upgrade` makes two builds on different days not byte-identical. Remove the overrides when Spring Boot ships the same or newer versions.
