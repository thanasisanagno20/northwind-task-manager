# Architecture

This document describes how the Northwind Task Manager is built. Requirement IDs (FR-x, SEC-x, …) refer to
[requirements-traceability.md](requirements-traceability.md); decisions are explained in [decisions.md](decisions.md);
the HTTP contract is in [api-contract.md](api-contract.md).

## 1. System context (C4 level 1)

```mermaid
flowchart LR
    lead["Team lead<br/>(assigner)"]
    member["Team member<br/>(assignee)"]
    tm["Northwind Task Manager<br/>(web app)"]
    kc["Keycloak<br/>(identity provider)"]
    lead -- "assigns and tracks tasks" --> tm
    member -- "views own tasks, updates status" --> tm
    lead -- "logs in" --> kc
    member -- "logs in" --> kc
    tm -- "validates tokens, lists assignees" --> kc
```

About 15 people use one shared instance. There is no external system other than Keycloak.

## 2. Containers (C4 level 2)

```mermaid
flowchart LR
    browser["Browser<br/>Angular SPA"]
    subgraph compose["docker compose network"]
        fe["frontend<br/>nginx: static SPA + reverse proxy<br/>:4200 → 8080 in container"]
        be["backend<br/>Spring Boot REST API<br/>:8081"]
        kc["keycloak<br/>realm northwind<br/>:8080 (mgmt :9000 internal)"]
        pg[("postgres<br/>DB keycloak + DB taskmanager")]
    end
    browser -- "HTTP :4200 (HTML, JS, /api/*)" --> fe
    browser -- "OIDC redirect, token, logout :8080" --> kc
    fe -- "/api, /v3/api-docs, /swagger-ui → backend:8081" --> be
    be -- "JWKS + Admin API (service account)<br/>http://keycloak:8080" --> kc
    be -- "JDBC (user taskmanager)" --> pg
    kc -- "JDBC (user keycloak)" --> pg
```

| Container | Technology | Responsibility |
|---|---|---|
| `frontend` | Angular SPA built with Node, served by nginx (non-root) | UI; proxies `/api` to the backend so the browser sees one origin (no CORS); sets security headers (CSP etc.). |
| `backend` | Spring Boot (Java 21) | REST API, authorization, business rules, persistence, OpenAPI. Stateless; trusts only JWTs from the `northwind` realm. |
| `keycloak` | Keycloak 26 in dev mode | Login page, token issuance, roles, users. Realm imported from `keycloak/northwind-realm.json` at startup. |
| `postgres` | PostgreSQL 17 | Two databases with separate least-privilege users: `keycloak` and `taskmanager`. |

Startup order is enforced by healthchecks: `postgres` → `keycloak` → `backend` → `frontend`
(`depends_on: condition: service_healthy`).

## 3. Authentication flow (Authorization Code + PKCE)

```mermaid
sequenceDiagram
    autonumber
    actor U as User
    participant SPA as Angular SPA (localhost:4200)
    participant KC as Keycloak (localhost:8080)
    participant API as Backend (/api via nginx)
    U->>SPA: open http://localhost:4200
    SPA->>SPA: auth guard: no valid token
    SPA->>SPA: create code_verifier + code_challenge (S256), state, nonce
    SPA->>KC: redirect /auth?response_type=code&client_id=task-manager-frontend&code_challenge=…
    U->>KC: username + password
    KC->>SPA: redirect /?code=…&state=…
    SPA->>KC: POST /token (code + code_verifier)
    KC-->>SPA: access_token (aud task-manager-backend, realm roles), id_token, refresh_token
    SPA->>API: GET /api/me  Authorization: Bearer <access_token>
    API->>API: verify signature (JWKS from keycloak:8080), exp, iss = http://localhost:8080/realms/northwind, aud
    API-->>SPA: 200 {id, username, fullName, role}
    Note over SPA,KC: Before expiry the SPA refreshes with the refresh_token (POST /token grant_type=refresh_token)
    U->>SPA: Logout
    SPA->>KC: redirect /logout?id_token_hint=…&post_logout_redirect_uri=http://localhost:4200/
    KC-->>SPA: session ended → next visit redirects to login
```

**Issuer pitfall.** The browser reaches Keycloak at `http://localhost:8080`, so tokens carry
`iss = http://localhost:8080/realms/northwind`. Inside the compose network the backend cannot use `localhost`;
it reaches Keycloak at `http://keycloak:8080`. Solution:
- Keycloak hostname v2: `KC_HOSTNAME=http://localhost:8080` fixes the public (front-channel) URL and therefore `iss`;
  `KC_HOSTNAME_BACKCHANNEL_DYNAMIC=true` lets back-channel requests use the host they came in on.
- Spring: `jwk-set-uri` points to the internal URL (`http://keycloak:8080/realms/northwind/protocol/openid-connect/certs`);
  a custom `JwtDecoder` validates `iss` against the **public** issuer and `aud` contains `task-manager-backend`.
  No OIDC discovery at startup, so the backend does not depend on the issuer URL being reachable from inside Docker.

Tokens are stored in `sessionStorage` (cleared when the tab closes), never in `localStorage`. The HTTP interceptor
adds the bearer token only to same-origin `/api` requests.

## 4. Backend structure

Package-by-feature under `com.northwind.taskmanager`:

```
security/      SecurityConfig, JwtDecoder (iss + aud), KeycloakRoleConverter, CurrentUser, 401/403 handlers
user/          AppUser entity, UserRepository, UserService (JWT upsert), KeycloakAdminClient, UserController (/api/me, /api/users/assignees)
task/          Task entity, TaskStatus (state machine), Priority, TaskRepository + TaskSpecifications,
               TaskService (authorization + rules), TaskController, DTOs (records), TaskMapper, OverduePolicy
history/       TaskStatusHistory entity, repository, HistoryService, controller (/api/tasks/{id}/history)
comment/       TaskComment entity, repository, CommentService, controller (/api/tasks/{id}/comments)
common/error/  GlobalExceptionHandler (RFC 9457 ProblemDetail), domain exceptions (NotFound, Conflict, InvalidTransition)
common/time/   Clock bean, business time zone property
config/        OpenAPI config, demo data seeding
```

Layering rule: controller → service → repository. Controllers deal only with DTOs (Java records); entities never
leave the service layer. Authorization lives in the service layer (see §6), so every entry point is covered.

## 5. Domain model

```mermaid
erDiagram
    APP_USER ||--o{ TASK : "assigned to"
    APP_USER ||--o{ TASK : "created by"
    TASK ||--o{ TASK_STATUS_HISTORY : "has"
    TASK ||--o{ TASK_COMMENT : "has"
    APP_USER ||--o{ TASK_STATUS_HISTORY : "changed by"
    APP_USER ||--o{ TASK_COMMENT : "authored"
    APP_USER {
        uuid id PK "Keycloak sub"
        varchar username UK
        varchar full_name
        timestamptz last_seen_at
    }
    TASK {
        bigint id PK
        varchar title "1..200"
        varchar description "<= 5000, nullable"
        varchar priority "LOW|MEDIUM|HIGH"
        varchar status "TODO|IN_PROGRESS|BLOCKED|DONE"
        date due_date
        uuid assignee_id FK
        uuid created_by_id FK
        timestamptz created_at
        timestamptz updated_at
        bigint version "optimistic lock"
    }
    TASK_STATUS_HISTORY {
        bigint id PK
        bigint task_id FK "on delete cascade"
        varchar from_status "null on creation"
        varchar to_status
        uuid changed_by_id FK
        timestamptz changed_at
    }
    TASK_COMMENT {
        bigint id PK
        bigint task_id FK "on delete cascade"
        uuid author_id FK
        varchar body "1..2000"
        timestamptz created_at
    }
```

Indexes: `task(assignee_id, created_at desc)`, `task(created_at desc)`, `task(status)`,
`task_status_history(task_id, changed_at)`, `task_comment(task_id, created_at)`.

### Status state machine

```mermaid
stateDiagram-v2
    [*] --> TODO: assigner creates
    TODO --> IN_PROGRESS: assignee / assigner
    IN_PROGRESS --> DONE: assignee / assigner
    IN_PROGRESS --> BLOCKED: assignee / assigner
    BLOCKED --> IN_PROGRESS: assignee / assigner
    DONE --> TODO: assigner only (reopen)
    note right of DONE
        The assigner may set any status from any status (A-02).
        The assignee is limited to the four solid transitions (A-03).
        Any other change → 409 Conflict.
    end note
```

`TaskStatus.canTransition(from, to, role)` is a pure function, unit-tested for every (from, to, role) combination.
Setting the same status again is rejected as a no-op (409) so history only records real changes.

### Overdue

`overdue = dueDate < today(APP_TIME_ZONE) && status != DONE`. `today` comes from an injected `Clock` and the
configured zone (default `Europe/Athens`), so tests use a fixed clock. The backend returns `overdue` in every task DTO.

## 6. Authorization

Two layers (SEC-01):
1. **Function level** — enforced in `SecurityFilterChain.authorizeHttpRequests` by method + path, so it runs before
   request-body binding and validation: `POST /api/tasks`, `PUT|DELETE /api/tasks/*`, `GET /api/users/assignees` need
   `ROLE_ASSIGNER`; every other `/api/**` needs `ROLE_ASSIGNER` or `ROLE_ASSIGNEE` (users with neither role → 403, A-07).
   `@PreAuthorize` on the service methods repeats the rule as defence in depth.
2. **Object level** — the service loads tasks through `findAccessible(id, caller)`: an assigner gets any task; an assignee
   gets the task only if `assignee_id = caller.id`, otherwise `TaskNotFoundException` → **404** (no difference between
   "missing" and "not yours", SEC-05). The list query adds `assignee_id = :callerId` for assignees and ignores the
   `assigneeId` filter (SEC-06).

| Endpoint | Assigner | Assignee (own task) | Assignee (foreign task) | No token |
|---|---|---|---|---|
| `GET /api/me` | 200 | 200 | — | 401 |
| `GET /api/users/assignees` | 200 | 403 | — | 401 |
| `GET /api/tasks` | 200 all (filters) | 200 own only | — (never listed) | 401 |
| `GET /api/tasks/{id}` | 200 | 200 | 404 | 401 |
| `POST /api/tasks` | 201 | 403 | — | 401 |
| `PUT /api/tasks/{id}` | 200 | 403 | 403 | 401 |
| `DELETE /api/tasks/{id}` | 204 | 403 | 403 | 401 |
| `PATCH /api/tasks/{id}/status` | 200 (any different status) | 200 / 409 (invalid transition or stale version) | 404 | 401 |
| `GET /api/tasks/{id}/history` | 200 | 200 | 404 | 401 |
| `GET /api/tasks/{id}/comments` | 200 | 200 | 404 | 401 |
| `POST /api/tasks/{id}/comments` | 201 | 201 | 404 | 401 |

**Check order (fixed, tested in L4):** 401 token → 403 role → 400 body/params → 404 object (ownership) →
409 state/version. So an assignee calling an assigner-only endpoint gets 403 even with an invalid body or a foreign id
(A-08), and an assignee changing the status of a foreign task gets 404 before the transition check, so the 409 message
never reveals another task's status. Missing task ids give 404 for everyone allowed to call the endpoint.

Testing note: `spring-security-test`'s `jwt()` post-processor bypasses the `JwtDecoder`, so L2 also signs real test
tokens with a test RSA key served from a stub JWKS endpoint to prove issuer, audience and expiry validation (SEC-03).

## 7. Users and assignees

- Every authenticated request upserts the caller into `app_user` (id = `sub`, `preferred_username`, `name`) so tasks can
  reference users by foreign key and show names without calling Keycloak per row.
- The assignee list comes from the Keycloak Admin API using the `task-manager-backend` service account, which has
  only `realm-management/view-users` (plus the `kc-admin-api` scope Keycloak 26.8 requires). Because
  `GET /roles/{role}/users` would also need `view-realm`, the backend lists users and filters by their realm role
  mappings (see ADR-018). Results are cached briefly
  (default 60 s) and upserted into `app_user` so a task can be assigned to someone who has never logged in.
- Create/update validates that the chosen assignee is in that list and is not the caller (A-05); otherwise 400 with a
  field error. On update the check runs only when `assigneeId` changes. The caller is excluded from the list.
  If Keycloak is unreachable and the cache is cold → 503 `keycloak-unavailable`.
- The Admin API endpoint is paginated; we pass `max` explicitly (ample for ~15 users).
- The upsert from JWT runs only after the role check and is keyed by `id` (`sub`), so a reused username cannot cause a 500.

## 8. Cross-cutting concerns

| Concern | Approach |
|---|---|
| Errors | `@RestControllerAdvice` returns RFC 9457 `application/problem+json` for 400 (with `errors[]` field list), 401, 403, 404, 409, 500. No stack traces or SQL messages in responses; unexpected errors are logged with a correlation id. |
| Validation | Bean Validation on request records; domain rules (transitions, assignee role) in the service. The frontend mirrors constraints for usability only. |
| Concurrency | `@Version` on `Task`; PUT and PATCH status both require `version`; the service compares it explicitly with the stored one (copying DTO fields onto a loaded entity would otherwise ignore it); stale → 409. `ObjectOptimisticLockingFailureException` (e.g. two concurrent PATCHes) also maps to 409. A status change bumps the version, so an open edit form gets 409 and reloads. |
| 401/403 bodies | Custom `AuthenticationEntryPoint` / `AccessDeniedHandler` write problem+json and keep the `WWW-Authenticate: Bearer` header; the advice never turns security exceptions into 500. |
| Time | Instants stored as `timestamptz` (UTC); due dates as `date`; business zone configurable. |
| Transactions | Status change + history row in one transaction; create writes the initial history row (`from_status = null`). |
| Logging | SLF4J; no tokens or personal data beyond user id in logs. |
| Frontend security | CSP (`default-src 'self'`; `connect-src 'self' http://localhost:8080`; `frame-src http://localhost:8080`; `frame-ancestors 'none'`), `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`. |
| Containers | Multi-stage builds; runtime images run as non-root; image tags pinned. |

## 9. Frontend structure

```
src/app/
  core/auth/     OIDC configuration, AuthService (signals: user, role), authGuard, authInterceptor (/api only)
  core/api/      TaskApi, UserApi, CommentApi, HistoryApi (typed HttpClient services), ProblemDetail model + form error mapper
  features/tasks/ TaskListPage, TaskTable, TaskFilters, TaskFormDialog, TaskDetailsDialog, StatusSelect, ConfirmDialog
  shared/        badges (status, priority, overdue), header, pipes
```

Standalone components, signals for state, reactive forms, strict TypeScript. One routed page (`/tasks`); everything
else is a dialog (FR-05).
