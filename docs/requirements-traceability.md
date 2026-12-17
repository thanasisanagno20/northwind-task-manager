# Requirements baseline and traceability matrix

This file is the single source of truth for **what** the system must do and **how we prove it**.
Each requirement comes from the assignment brief (translated from Greek) and has a stable ID:

| Prefix | Meaning |
|---|---|
| `FR` | Functional requirement |
| `NFR` | Non-functional requirement (technology, deployment, quality) |
| `SEC` | Security requirement (derived from the brief and from OWASP API Top 10 / RFC 9700) |
| `EV` | Evaluation criterion stated by the assessors |
| `DEL` | Deliverable |
| `BON` | Bonus feature |

Test layers (see the test strategy in the README): **L1** backend unit, **L2** backend integration
(Testcontainers), **L3** frontend unit, **L4** black-box API security (Playwright against the compose stack),
**L5** end-to-end UI (Playwright), **L6** static/security scans, **L7** CI.

The columns *Code* and *Test* show where each requirement is implemented and proven (P8.5 traceability closure).
Paths are relative to the repository root; a bare file name next to a folder lives in that folder. *Planned* columns keep the original intent.
The L5 browser tests are in `e2e/tests/`: `auth.spec.ts` (FR-01 to FR-04, SEC-07), `assigner.spec.ts` (FR-20 to
FR-27, FR-45) and `assignee.spec.ts` (FR-30 to FR-34, FR-41, FR-42, BON-03, BON-04).

---

## 1. Functional requirements

### 1.1 Authentication and layout

| ID | Requirement | Source (brief) | Planned component | Planned test | Code | Test |
|---|---|---|---|---|---|---|
| FR-01 | An unauthenticated user is redirected automatically to the Keycloak login page. | Pages §1 Login | frontend `core/auth` guard + OIDC init | L3 guard spec; L5 `redirects to Keycloak` | frontend/src/app/core/auth/auth.guard.ts | frontend/src/app/core/auth/auth.guard.spec.ts, auth.service.spec.ts; e2e/tests/auth.spec.ts |
| FR-02 | After login the user returns to the app and sees the task list. | Pages §1 Login | frontend OIDC callback → `/tasks` route | L5 login per role | frontend/src/app/core/auth/auth.service.ts, app.routes.ts | frontend/src/app/core/auth/auth.service.spec.ts; suite logs in through the real PKCE form for each user |
| FR-03 | Every page shows the logged-in user's name. | Pages §1 Login | frontend header component (`GET /api/me`) | L3 header spec; L5 | frontend/src/app/shared/header/header.ts; backend/src/main/java/com/northwind/taskmanager/user/UserController.java | frontend/src/app/shared/header/header.spec.ts; backend/src/test/java/com/northwind/taskmanager/user/UserApiIntegrationTest.java |
| FR-04 | Every page shows a Logout button that ends the session. | Pages §1 Login | frontend header + Keycloak end-session (`id_token_hint`) | L5 logout → revisit redirects to login | frontend/src/app/shared/header/header.ts, core/auth/auth.service.ts | frontend/src/app/shared/header/header.spec.ts, core/auth/auth.service.spec.ts |
| FR-05 | The app has only two pages: Login (Keycloak) and Task List; create/edit/status change happen on the Task List page (modal). | Pages §2 | frontend routes (`/tasks` only) + modals | L5 (no other routes; modals) | frontend/src/app/app.routes.ts, features/tasks/task-list-page.ts, task-form-dialog.ts, task-details-dialog.ts | frontend/src/app/app.spec.ts, features/tasks/task-list-page.spec.ts |

### 1.2 Task list by role

| ID | Requirement | Source | Planned component | Planned test | Code | Test |
|---|---|---|---|---|---|---|
| FR-10 | An assigner sees all tasks. | List table | backend `TaskService.list` + `TaskSpecifications` | L2 list matrix; L5 | backend/src/main/java/com/northwind/taskmanager/task/TaskService.java, TaskSpecifications.java | backend/src/test/java/com/northwind/taskmanager/task/TaskQueryIntegrationTest.java |
| FR-11 | An assignee sees only tasks assigned to them; filtering is done in the backend. | List table + "filtering MUST happen in the backend" | backend repository query with caller id | L2; L4 IDOR via list filter | backend/src/main/java/com/northwind/taskmanager/task/TaskSpecifications.java, TaskService.java | backend/src/test/java/com/northwind/taskmanager/task/TaskQueryIntegrationTest.java, AuthorizationMatrixIntegrationTest.java; scripts/api-security-suite.mjs |
| FR-12 | Both lists are sorted by `createdAt` descending. | List table | backend query `ORDER BY created_at DESC` | L2 sort test; L5 newest-first | backend/src/main/java/com/northwind/taskmanager/task/TaskRepository.java, TaskService.java | backend/src/test/java/com/northwind/taskmanager/task/TaskQueryIntegrationTest.java |
| FR-13 | Each row shows at least: title, status, priority, due date, assignee, created by, created at. | List content | backend `TaskSummaryDto`; frontend task table | L3 table spec; L5 | backend/src/main/java/com/northwind/taskmanager/task/TaskSummary.java, TaskMapper.java; frontend/src/app/features/tasks/task-table.ts | backend/src/test/java/com/northwind/taskmanager/task/TaskMapperTest.java; frontend/src/app/features/tasks/task-table.spec.ts |

### 1.3 Assigner capabilities

| ID | Requirement | Source | Planned component | Planned test | Code | Test |
|---|---|---|---|---|---|---|
| FR-20 | Assigner can create a task with title, description, priority (LOW/MEDIUM/HIGH), due date and assignee. | Assigner can | `POST /api/tasks`; frontend create modal | L2; L5 create | backend/src/main/java/com/northwind/taskmanager/task/TaskController.java, TaskService.java, CreateTaskRequest.java; frontend/src/app/features/tasks/task-form-dialog.ts | backend/src/test/java/com/northwind/taskmanager/task/TaskCommandIntegrationTest.java; frontend/src/app/features/tasks/task-form-dialog.spec.ts |
| FR-21 | `createdBy` and `createdAt` are set automatically from the logged-in user and the current time (never from the client). | Assigner can | `TaskService.create` with `Clock` + current user | L2 (client-sent values ignored) | backend/src/main/java/com/northwind/taskmanager/task/TaskService.java | backend/src/test/java/com/northwind/taskmanager/task/TaskCommandIntegrationTest.java |
| FR-22 | Assigner can edit any field of any task, including reassigning it. | Assigner can | `PUT /api/tasks/{id}`; frontend edit modal | L2 reassignment; L5 edit + reassign | backend/src/main/java/com/northwind/taskmanager/task/TaskController.java, TaskService.java, UpdateTaskRequest.java | backend/src/test/java/com/northwind/taskmanager/task/TaskCommandIntegrationTest.java; frontend/src/app/features/tasks/task-form-dialog.spec.ts |
| FR-23 | Assigner can delete a task. | Assigner can | `DELETE /api/tasks/{id}`; delete confirmation | L2; L5 delete | backend/src/main/java/com/northwind/taskmanager/task/TaskController.java, TaskService.java; frontend/src/app/features/tasks/confirm-dialog.ts | backend/src/test/java/com/northwind/taskmanager/task/TaskCommandIntegrationTest.java; frontend/src/app/features/tasks/confirm-dialog.spec.ts |
| FR-24 | Assigner can filter the list by status. | Assigner can | `GET /api/tasks?status=`; frontend filter | L2; L5 (request carries param) | backend/src/main/java/com/northwind/taskmanager/task/TaskFilter.java, TaskSpecifications.java; frontend/src/app/features/tasks/task-filters.ts | backend/src/test/java/com/northwind/taskmanager/task/TaskQueryIntegrationTest.java; frontend/src/app/features/tasks/task-filters.spec.ts |
| FR-25 | Assigner can filter the list by assignee. | Assigner can | `GET /api/tasks?assigneeId=`; frontend filter | L2; L5 | backend/src/main/java/com/northwind/taskmanager/task/TaskFilter.java, TaskSpecifications.java; frontend/src/app/features/tasks/task-filters.ts | backend/src/test/java/com/northwind/taskmanager/task/TaskQueryIntegrationTest.java; frontend/src/app/features/tasks/task-filters.spec.ts |
| FR-26 | Assigner can change the status of any task (to any status). | Assigner can + assumption A-02 | `PATCH /api/tasks/{id}/status` | L1 state machine; L2 | backend/src/main/java/com/northwind/taskmanager/task/TaskService.java, TaskStatus.java | backend/src/test/java/com/northwind/taskmanager/task/TaskStatusTest.java, StatusChangeIntegrationTest.java |
| FR-27 | The assignee picker offers only users with the `assignee` role; the backend rejects any other user. | Derived from "exactly one assignee" + roles | `UserService` (Keycloak admin API) + validation | L2 (non-assignee → 400) | backend/src/main/java/com/northwind/taskmanager/user/AssigneeDirectory.java, KeycloakAdminClient.java, UserService.java | backend/src/test/java/com/northwind/taskmanager/user/AssigneeDirectoryTest.java, KeycloakAdminClientTest.java, task/TaskCommandIntegrationTest.java, task/AssigneeCacheIntegrationTest.java |

### 1.4 Assignee capabilities

| ID | Requirement | Source | Planned component | Planned test | Code | Test |
|---|---|---|---|---|---|---|
| FR-30 | Assignee sees only their own tasks. | Assignee can | see FR-11 | L2; L4 | see FR-11 | see FR-11 |
| FR-31 | Assignee sees task details: title, description, priority, due date, who assigned it. | Assignee can | `GET /api/tasks/{id}`; details modal | L2; L5 | backend/src/main/java/com/northwind/taskmanager/task/TaskController.java, TaskDetails.java; frontend/src/app/features/tasks/task-details-dialog.ts | backend/src/test/java/com/northwind/taskmanager/task/TaskQueryIntegrationTest.java; frontend/src/app/features/tasks/task-details-dialog.spec.ts |
| FR-32 | Assignee can change the status of their own tasks (within the allowed transitions). | Assignee can | `PATCH /api/tasks/{id}/status` + ownership check | L1; L2; L5 status flow | backend/src/main/java/com/northwind/taskmanager/task/TaskService.java, TaskStatus.java; frontend/src/app/features/tasks/status-select.ts | backend/src/test/java/com/northwind/taskmanager/task/TaskStatusTest.java, StatusChangeIntegrationTest.java; frontend/src/app/features/tasks/status-select.spec.ts |
| FR-33 | Assignee cannot create, edit, delete or assign tasks. | Assignee cannot | `@PreAuthorize("hasRole('ASSIGNER')")` on those operations; UI hides controls | L2 matrix (403); L4; L3 visibility; L5 | backend/src/main/java/com/northwind/taskmanager/task/TaskController.java (@PreAuthorize); frontend/src/app/features/tasks/task-list-page.ts | backend/src/test/java/com/northwind/taskmanager/MethodSecurityIntegrationTest.java, AuthorizationMatrixIntegrationTest.java; scripts/api-security-suite.mjs; frontend/src/app/features/tasks/task-list-page.spec.ts |
| FR-34 | Assignee cannot see or change other users' tasks (response 404, not 403, to avoid ID enumeration). | Assignee cannot + SEC-05 | ownership check in `TaskService` | L2 matrix (foreign → 404); L4 | backend/src/main/java/com/northwind/taskmanager/task/TaskAccess.java, TaskService.java | backend/src/test/java/com/northwind/taskmanager/AuthorizationMatrixIntegrationTest.java; scripts/api-security-suite.mjs |

### 1.5 Statuses and rules

| ID | Requirement | Source | Planned component | Planned test | Code | Test |
|---|---|---|---|---|---|---|
| FR-40 | Statuses are TODO, IN_PROGRESS, DONE, BLOCKED. | Statuses | `TaskStatus` enum; DB check constraint | L1 | backend/src/main/java/com/northwind/taskmanager/task/TaskStatus.java; V1__create_schema.sql | backend/src/test/java/com/northwind/taskmanager/task/TaskStatusTest.java, SchemaMigrationIntegrationTest.java |
| FR-41 | Assignee transitions: TODO→IN_PROGRESS, IN_PROGRESS→DONE, IN_PROGRESS→BLOCKED, BLOCKED→IN_PROGRESS. Anything else → 409 with a clear message. | Statuses + A-02, A-03 | `TaskStatus.canTransition(from, to, role)` | L1 every (from,to,role); L2 409; L4 | backend/src/main/java/com/northwind/taskmanager/task/TaskStatus.java, InvalidStatusTransitionException.java | backend/src/test/java/com/northwind/taskmanager/task/TaskStatusTest.java, StatusChangeIntegrationTest.java; scripts/api-security-suite.mjs |
| FR-42 | The status dropdown shows only the transitions allowed for the current role and status. | Derived (UI clarity) | backend `allowedTransitions` field in task DTOs (from `TaskStatus.canTransition`); frontend status select | L2; L3 | backend/src/main/java/com/northwind/taskmanager/task/TaskStatus.java, TaskMapper.java; frontend/src/app/features/tasks/status-select.ts | backend/src/test/java/com/northwind/taskmanager/task/TaskMapperTest.java; frontend/src/app/features/tasks/status-select.spec.ts |
| FR-43 | Each task has exactly one assignee (required, non-null). | Rules | DB `NOT NULL` FK; bean validation | L2 (missing assignee → 400) | V1__create_schema.sql; backend/src/main/java/com/northwind/taskmanager/task/CreateTaskRequest.java | backend/src/test/java/com/northwind/taskmanager/task/TaskRequestValidationTest.java, SchemaMigrationIntegrationTest.java |
| FR-44 | New tasks start in status TODO (client cannot choose). | Rules | `TaskService.create` | L2; L5 | backend/src/main/java/com/northwind/taskmanager/task/TaskService.java | backend/src/test/java/com/northwind/taskmanager/task/TaskCommandIntegrationTest.java |
| FR-45 | The UI clearly shows when a task is overdue (row highlight + "Overdue" badge). Overdue = `dueDate < today (Europe/Athens) AND status != DONE`, computed by the backend. | Rules + A-01 | backend `OverduePolicy` with `Clock`; frontend badge | L1 (past, today, DONE); L3 badge; L5 | backend/src/main/java/com/northwind/taskmanager/task/OverduePolicy.java; frontend/src/app/shared/badges/badges.ts | backend/src/test/java/com/northwind/taskmanager/task/OverduePolicyTest.java; frontend/src/app/shared/badges/badges.spec.ts |

---

## 2. Non-functional requirements

| ID | Requirement | Source | Planned component | Planned test | Code | Test |
|---|---|---|---|---|---|---|
| NFR-01 | Frontend is Angular. | Tech | `frontend/` | L3, L7 build | frontend/ | frontend/src/app/**/*.spec.ts; CI frontend job |
| NFR-02 | Backend is a Java Spring Boot REST API. | Tech | `backend/` (Spring Boot 3.5, Java 21) | L1, L2 | backend/ | backend/src/test/java/com/northwind/taskmanager/ (unit + integration) |
| NFR-03 | Database is PostgreSQL. | Tech | postgres service; Flyway migrations | L2 Testcontainers | docker-compose.yml (postgres); db/migration/V1, V2 | backend/src/test/java/com/northwind/taskmanager/SchemaMigrationIntegrationTest.java (Testcontainers) |
| NFR-04 | Authentication via Keycloak (OAuth2/OIDC). | Tech | realm `northwind`; resource server; frontend OIDC | L4, L5 | keycloak/northwind-realm.json; backend/src/main/java/com/northwind/taskmanager/security/; frontend/src/app/core/auth/ | backend/src/test/java/com/northwind/taskmanager/security/TokenValidationIntegrationTest.java; scripts/api-security-suite.mjs |
| NFR-05 | Two Keycloak realm roles: `assigner` and `assignee`. | Tech | `keycloak/northwind-realm.json` | L4 token check in global setup | keycloak/northwind-realm.json | backend/src/test/java/com/northwind/taskmanager/security/KeycloakRealmRoleConverterTest.java; scripts/api-security-suite.mjs |
| NFR-06 | At least 1 assigner and 2 assignee test users (we ship alice; bob, carol, dave). | Tech | realm JSON users | L4/L5 log in as each | keycloak/northwind-realm.json (alice, bob, carol, dave) | scripts/api-security-suite.mjs logs in as each user |
| NFR-07 | Realm configuration is imported automatically at startup, no admin-console clicks. | Tech | `start-dev --import-realm` + mount | L7 compose job (fresh volume) | docker-compose.yml (keycloak: start-dev --import-realm); docker/keycloak/entrypoint.sh | CI stack job; manual P6 gate |
| NFR-08 | One `docker-compose.yml` with services postgres, keycloak, backend, frontend. | Docker | `docker-compose.yml` | L7 | docker-compose.yml | CI stack job; manual P6 gate |
| NFR-09 | The whole app starts with exactly `docker compose up --build`, with zero manual steps. | Docker | compose healthchecks + `depends_on: service_healthy` | L7 `up --build --wait`; P9.1 fresh clone | docker-compose.yml (healthchecks, depends_on) | CI stack job (up --build --wait); P9.1 fresh clone |
| NFR-10 | Backend and frontend each have their own Dockerfile. | Docker | `backend/Dockerfile`, `frontend/Dockerfile` | L7 | backend/Dockerfile, frontend/Dockerfile | CI stack job; manual P6 gate |
| NFR-11 | Proper error handling: consistent RFC 9457 Problem Details, no stack traces. | Evaluation | `common/error/GlobalExceptionHandler` | L2 ProblemDetail shape; L4 | backend/src/main/java/com/northwind/taskmanager/common/error/GlobalExceptionHandler.java, ProblemType.java | backend/src/test/java/com/northwind/taskmanager/common/error/GlobalExceptionHandlerTest.java, ProblemDetailIntegrationTest.java; scripts/api-security-suite.mjs |
| NFR-12 | Proper validation: title 1–200, description ≤ 5000, priority enum, due date and assignee required, comment ≤ 2000; field errors returned and shown inline in forms. | Evaluation + design §2 | bean validation; frontend form error mapping | L1/L2; L3; L4 | backend/src/main/java/com/northwind/taskmanager/task/*Request.java, common/validation/, TaskLimits.java; frontend/src/app/features/tasks/task-form.validators.ts | backend/src/test/java/com/northwind/taskmanager/task/TaskRequestValidationTest.java, TextLimitsContractTest.java; frontend/src/app/features/tasks/task-form.validators.spec.ts, task-form-dialog.spec.ts |
| NFR-13 | Concurrent edits do not silently overwrite each other (optimistic locking → 409). | Design decision | `@Version` on `Task` | L2 | backend/src/main/java/com/northwind/taskmanager/task/Task.java (@Version), StaleTaskVersionException.java | backend/src/test/java/com/northwind/taskmanager/task/TaskCommandIntegrationTest.java, StatusChangeIntegrationTest.java |
| NFR-14 | Clean, organized, readable code; layered by feature. | Evaluation | package-by-feature; lint | L6 lint; P7.5 review | package-by-feature layout; line comments everywhere | ESLint (CI frontend job); P7.5 review |
| NFR-15 | Times stored as UTC instants (`timestamptz`); due dates are dates; business time zone configurable (default Europe/Athens). | Design decision | `Instant`, `LocalDate`, `app.time-zone` | L1 | backend/src/main/java/com/northwind/taskmanager/common/time/TimeConfig.java, BusinessTimeProperties.java; V1__create_schema.sql | backend/src/test/java/com/northwind/taskmanager/task/OverduePolicyTest.java, SchemaMigrationIntegrationTest.java |

## 3. Security requirements

| ID | Requirement | Source | Planned component | Planned test | Code | Test |
|---|---|---|---|---|---|---|
| SEC-01 | Permissions are enforced in the backend, never only in the UI. | Evaluation ("permissions enforced in the backend") | `@PreAuthorize` + service ownership checks | L2 matrix; L4 | backend/src/main/java/com/northwind/taskmanager/security/SecurityConfig.java, task/TaskAccess.java | backend/src/test/java/com/northwind/taskmanager/AuthorizationMatrixIntegrationTest.java, MethodSecurityIntegrationTest.java; scripts/api-security-suite.mjs |
| SEC-02 | Every `/api/**` request needs a valid bearer token; missing/invalid/expired → 401. | Derived | Spring resource server | L2; L4 | backend/src/main/java/com/northwind/taskmanager/security/SecurityConfig.java, ProblemDetailAuthenticationEntryPoint.java | backend/src/test/java/com/northwind/taskmanager/security/SecurityRulesIntegrationTest.java; scripts/api-security-suite.mjs |
| SEC-03 | Tokens are validated for signature, expiry, issuer (public URL) and audience `task-manager-backend`. | Design (issuer pitfall) | `SecurityConfig` JWT decoder | L2 (wrong aud/iss → 401); L4 tampered | backend/src/main/java/com/northwind/taskmanager/security/JwtDecoderConfig.java | backend/src/test/java/com/northwind/taskmanager/security/TokenValidationIntegrationTest.java; scripts/api-security-suite.mjs |
| SEC-04 | Function-level authorization: assigner-only endpoints return 403 to assignees (OWASP API5). | Derived | `@PreAuthorize` | L2; L4 | backend/src/main/java/com/northwind/taskmanager/task/TaskController.java (@PreAuthorize) | backend/src/test/java/com/northwind/taskmanager/MethodSecurityIntegrationTest.java, AuthorizationMatrixIntegrationTest.java; scripts/api-security-suite.mjs |
| SEC-05 | Object-level authorization: assignees get 404 for tasks, history and comments that are not theirs (OWASP API1 BOLA). | Derived | `TaskService.findAccessible` | L2; L4 | backend/src/main/java/com/northwind/taskmanager/task/TaskAccess.java, comment/CommentService.java, history/StatusHistoryService.java | backend/src/test/java/com/northwind/taskmanager/AuthorizationMatrixIntegrationTest.java, comment/CommentIntegrationTest.java, history/StatusHistoryIntegrationTest.java; scripts/api-security-suite.mjs |
| SEC-06 | Server never trusts client-sent `createdBy`, `createdAt`, `status` on create, or `assigneeId` filter for assignees. | Design | DTOs without those fields; service logic | L2; L4 IDOR via filter | backend/src/main/java/com/northwind/taskmanager/task/CreateTaskRequest.java, TaskService.java | backend/src/test/java/com/northwind/taskmanager/task/TaskCommandIntegrationTest.java; scripts/api-security-suite.mjs |
| SEC-07 | Frontend uses Authorization Code + PKCE (S256); public client has exact redirect URIs, no implicit and no password grant. | RFC 9700 / RFC 7636 | realm client config; OIDC lib config | L5 real login; realm JSON review | keycloak/northwind-realm.json; frontend/src/app/core/auth/auth.config.ts | frontend/src/app/core/auth/auth.service.spec.ts; scripts/api-security-suite.mjs (also checks the password grant is refused) |
| SEC-08 | Tokens kept in sessionStorage/memory (never localStorage); bearer token sent only to `/api`. | Design | OIDC storage config; interceptor | L3 interceptor spec | frontend/src/app/core/auth/auth.config.ts, auth.interceptor.ts | frontend/src/app/core/auth/auth.interceptor.spec.ts, auth.service.spec.ts |
| SEC-09 | Least privilege: backend service account has only `view-users`; Keycloak and app use separate DB users and databases. | Design | realm JSON; postgres init script | L4 (assignee list works); review | keycloak/northwind-realm.json; docker/postgres/init/01-create-databases.sh | backend/src/test/java/com/northwind/taskmanager/user/KeycloakAdminClientTest.java; manual P2.2 gate (cross-database access denied) |
| SEC-10 | Security headers on the frontend (CSP, X-Content-Type-Options, Referrer-Policy, frame-ancestors). | Design | `frontend/nginx.conf` | L4 header assertions | frontend/nginx/default.conf | scripts/api-security-suite.mjs (header assertions) |
| SEC-11 | Containers run as non-root; images pinned to exact versions. | Design | Dockerfiles; compose | L6 Trivy; review | backend/Dockerfile, frontend/Dockerfile, docker-compose.yml | review; Trivy image scan in the CI stack job (.trivyignore) |
| SEC-12 | No secrets committed; `.env` ignored; random per-installation secrets. | Git rules | `docker/secrets/init-secrets.sh`, `.env.example` | P9.2 gitleaks; L6 | docker/secrets/init-secrets.sh, .gitignore | P9.2 history audit; gitleaks job in CI |

## 4. Evaluation criteria (how we prove each)

| ID | Criterion | Proven by |
|---|---|---|
| EV-01 | Keycloak login works. | FR-01, FR-02 → L5 login per role; L4 global setup uses the real PKCE flow |
| EV-02 | Each role sees the correct list and sort order. | FR-10–FR-12 → L2, L5 |
| EV-03 | Both roles behave exactly as described. | FR-20–FR-45 → L1, L2, L5 |
| EV-04 | Permissions are enforced in the backend. | SEC-01, SEC-04, SEC-05 → L2 matrix, L4 |
| EV-05 | One-command Docker Compose startup. | NFR-07–NFR-10 → L7 compose job, P9.1 fresh-clone check |
| EV-06 | Clean, organized, readable code. | NFR-14 → lint, code-review agent passes, P7.5 |
| EV-07 | Proper error handling and validation. | NFR-11, NFR-12 → L2, L3, L4 |
| EV-08 | Commit granularity and message quality. | DEL-02 → P9.2 history audit |
| EV-09 | README quality. | DEL-03 → P8.4 documentation review, P9.1 (README followed verbatim) |
| EV-10 | Candidate can demo each role and explain the code. | Demo script delivered at P9.3; seed data P4.4 |

## 5. Deliverables

| ID | Deliverable | Proven by |
|---|---|---|
| DEL-01 | Public GitHub repository. | P9.3 (made public with user's OK) |
| DEL-02 | Clean history of small logical commits with descriptive messages (no "fix", "update", "wip"). | P9.2 |
| DEL-03 | README: how to run; test users + passwords; assumptions and design decisions; future improvements. | P8.1, P8.4, P9.1 |

## 6. Bonus features (in scope)

| ID | Bonus | Tier | Planned component | Planned test | Code | Test |
|---|---|---|---|---|---|---|
| BON-01 | Unit and integration tests. | Must (L1, L2, L4) / Should (L3, L5) | `backend/src/test`, `frontend/**/*.spec.ts`, `e2e/` | CI | backend/src/test, frontend/**/*.spec.ts, scripts/api-security-suite.mjs | 260 backend + 138 frontend tests; 33 API checks; 15 browser tests; all in CI |
| BON-02 | Swagger / OpenAPI with OAuth2 PKCE login in Swagger UI; spec exported to `docs/openapi.json`. | Should | springdoc config | L2 (`/v3/api-docs` reachable); L4 | backend/src/main/java/com/northwind/taskmanager/common/openapi/OpenApiConfig.java; docs/openapi.json | backend/src/test/java/com/northwind/taskmanager/common/openapi/OpenApiIntegrationTest.java |
| BON-03 | Status-change history (who, from, to, when), including creation; written in the same transaction. | Should | `history` package; `GET /api/tasks/{id}/history` | L2; L5 | backend/src/main/java/com/northwind/taskmanager/history/ (StatusHistoryService, StatusHistoryController) | backend/src/test/java/com/northwind/taskmanager/history/StatusHistoryIntegrationTest.java, StatusHistoryAtomicityIntegrationTest.java |
| BON-04 | Comments on tasks (assigner on any task, assignee only on own tasks, 404 otherwise). | Should | `comment` package; `GET/POST /api/tasks/{id}/comments` | L2; L4; L5 | backend/src/main/java/com/northwind/taskmanager/comment/ (CommentService, CommentController) | backend/src/test/java/com/northwind/taskmanager/comment/CommentIntegrationTest.java |
| BON-05 | Pagination and search. | **Won't** (this release) | — | — (README future work) | | |

---

## 7. Assumptions and open points (P0.3)

Decisions made where the brief is silent. Each one is repeated in the README *Assumptions* section.

| ID | Assumption | Why |
|---|---|---|
| A-01 | Due dates are date-only (no time). A task is overdue when `dueDate < today` in the business time zone (Europe/Athens, configurable via `APP_TIME_ZONE`) **and** status is not DONE. A task due today is not overdue. | Simplest reading of "due date"; Northwind is in Greece. |
| A-02 | The assigner may set any status from any status (including DONE → TODO to reopen). | Brief says assigner can "change status of any task" with no restriction; leads need to correct mistakes. |
| A-03 | The assignee follows only the four listed transitions. In particular the assignee cannot reopen a DONE task, cannot skip TODO → DONE, and cannot go BLOCKED → DONE. | Brief lists the flow explicitly; anything else would need a lead. |
| A-04 | Overdue status is computed by the backend and exposed as `overdue: boolean` so the UI and API agree. | One source of truth; testable with a fixed `Clock`. |
| A-05 | The list of assignable users is the set of Keycloak users with realm role `assignee` (read via the Keycloak Admin API with a least-privilege service account). An assigner cannot assign a task to themselves. | Matches the two-role model; avoids a second user registry. |
| A-06 | Users are mirrored into an `app_user` table (Keycloak `sub`, username, full name) on each authenticated request, so tasks can reference users by foreign key and show names. | Keeps names in the list without calling Keycloak per row. |
| A-07 | A user with both roles is treated as an assigner. A user with neither role gets 403 on all task endpoints. | Defensive default; not expected with the shipped realm. |
| A-08 | Requests for a task that does not exist or is not visible to the caller both return 404. Assignee attempts at assigner-only operations return 403 (the operation is forbidden regardless of the object). | OWASP API1 (avoid ID enumeration) vs API5 (function-level). |
| A-09 | Deleting a task also deletes its history and comments (cascade). There is no soft delete. | Brief asks for delete; audit export is future work. |
| A-10 | Comments are immutable (no edit/delete) in this release. | Not in the brief; keeps the bonus small. |
| A-11 | UI and documentation are in English. | Brief is translated; code and docs in one language. |
| A-12 | No credential is committed. Passwords and secrets are generated randomly on the first start (`secrets-init`) and the demo logins are printed in its log; production would use a secrets manager (ADR-019). | Brief requires zero manual steps; the owner asked for no plaintext credentials in the repository. |
| A-13 | Ports: frontend `4200`, Keycloak `8080` (and management `9000` internal only), backend `8081` exposed only for Swagger convenience; the UI reaches the API through the nginx `/api` proxy. | Matches the Keycloak redirect URIs and avoids CORS. |
| A-14 | Single team, single realm, no multi-tenancy; ~15 users, so one modular monolith, one Postgres, no cache or broker. | Brief scale. |
| A-15 | Seed demo tasks (including overdue, blocked and done examples) are loaded at startup so the demo works immediately. Due dates are relative to the current date so the overdue examples stay correct whenever the demo runs. | Supports EV-10; seed keyed to fixed realm user IDs. |
| A-16 | After reassignment the new assignee sees the task's full history and comments (including the previous assignee's); the previous assignee then gets 404. Reassignment itself is not recorded in the status history (future work). | One team, shared context; keeps history focused on status, as the brief asks. |

**Confirmed by the product owner (2026-12-09):**
- A-02 / A-03 — the assigner may change any status, including reopening a DONE task; the assignee is limited to the four listed transitions.
- A-05 — an assigner cannot assign a task to themselves; only users with the `assignee` role are valid assignees.

## 8. Scope

**In scope (v1.0.0):** everything in sections 1–6 marked Must or Should: two pages, role-based list/actions,
backend authorization, Docker Compose one-command start, tests L1–L5 + CI, Swagger, status history,
comments, README and the documentation set (`docs/`), demo seed data.

**Could (after v1.0.0, droppable):** dependency/image/secret scanning in CI (L6), `docs/operations.md`,
automatic manual screenshots, `CONTRIBUTING.md`, `CHANGELOG.md`, markdown link check, `scripts/qa.ps1`.

**Out of scope (Won't, listed in README future work):** pagination and search, notifications (email/in-app),
continuous delivery (image publishing, deployments), multi-tenancy, additional pages, production-grade
Keycloak (TLS, real hostname), secrets management.

## 9. Coverage self-check

Every sentence of the brief's assignment section maps to at least one ID:

| Brief section | IDs |
|---|---|
| Context (Northwind, forgotten tasks) | README overview; A-14 |
| Page 1 Login (redirect, return, name, logout) | FR-01–FR-04 |
| Page 2 Task List (single page, modals) | FR-05 |
| List by role + "filtering in backend" | FR-10–FR-12, SEC-01, SEC-05 |
| Row columns | FR-13 |
| Assigner capabilities | FR-20–FR-27 |
| Assignee capabilities / cannot | FR-30–FR-34, SEC-04, SEC-05 |
| Statuses | FR-40–FR-42, A-02, A-03 |
| Rules (one assignee, TODO start, overdue) | FR-43–FR-45, A-01, A-04 |
| Tech (Angular, Spring Boot, Postgres, Keycloak, roles, users, auto import) | NFR-01–NFR-07 |
| Docker Compose (one file, 4 services, one command, own Dockerfiles) | NFR-08–NFR-10 |
| Deliverables (public repo, commits, README) | DEL-01–DEL-03 |
| Evaluation criteria | EV-01–EV-10 |
| Bonus (tests, Swagger, history, comments, pagination) | BON-01–BON-05 |
