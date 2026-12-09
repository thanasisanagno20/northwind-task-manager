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

The columns *Code* and *Test* are filled in during implementation (P8.5 traceability closure). Until then,
*Planned component* and *Planned test* show the intended location.

---

## 1. Functional requirements

### 1.1 Authentication and layout

| ID | Requirement | Source (brief) | Planned component | Planned test | Code | Test |
|---|---|---|---|---|---|---|
| FR-01 | An unauthenticated user is redirected automatically to the Keycloak login page. | Pages §1 Login | frontend `core/auth` guard + OIDC init | L3 guard spec; L5 `redirects to Keycloak` | | |
| FR-02 | After login the user returns to the app and sees the task list. | Pages §1 Login | frontend OIDC callback → `/tasks` route | L5 login per role | | |
| FR-03 | Every page shows the logged-in user's name. | Pages §1 Login | frontend header component (`GET /api/me`) | L3 header spec; L5 | | |
| FR-04 | Every page shows a Logout button that ends the session. | Pages §1 Login | frontend header + Keycloak end-session (`id_token_hint`) | L5 logout → revisit redirects to login | | |
| FR-05 | The app has only two pages: Login (Keycloak) and Task List; create/edit/status change happen on the Task List page (modal). | Pages §2 | frontend routes (`/tasks` only) + modals | L5 (no other routes; modals) | | |

### 1.2 Task list by role

| ID | Requirement | Source | Planned component | Planned test | Code | Test |
|---|---|---|---|---|---|---|
| FR-10 | An assigner sees all tasks. | List table | backend `TaskService.list` + `TaskSpecifications` | L2 list matrix; L5 | | |
| FR-11 | An assignee sees only tasks assigned to them; filtering is done in the backend. | List table + "filtering MUST happen in the backend" | backend repository query with caller id | L2; L4 IDOR via list filter | | |
| FR-12 | Both lists are sorted by `createdAt` descending. | List table | backend query `ORDER BY created_at DESC` | L2 sort test; L5 newest-first | | |
| FR-13 | Each row shows at least: title, status, priority, due date, assignee, created by, created at. | List content | backend `TaskSummaryDto`; frontend task table | L3 table spec; L5 | | |

### 1.3 Assigner capabilities

| ID | Requirement | Source | Planned component | Planned test | Code | Test |
|---|---|---|---|---|---|---|
| FR-20 | Assigner can create a task with title, description, priority (LOW/MEDIUM/HIGH), due date and assignee. | Assigner can | `POST /api/tasks`; frontend create modal | L2; L5 create | | |
| FR-21 | `createdBy` and `createdAt` are set automatically from the logged-in user and the current time (never from the client). | Assigner can | `TaskService.create` with `Clock` + current user | L2 (client-sent values ignored) | | |
| FR-22 | Assigner can edit any field of any task, including reassigning it. | Assigner can | `PUT /api/tasks/{id}`; frontend edit modal | L2 reassignment; L5 edit + reassign | | |
| FR-23 | Assigner can delete a task. | Assigner can | `DELETE /api/tasks/{id}`; delete confirmation | L2; L5 delete | | |
| FR-24 | Assigner can filter the list by status. | Assigner can | `GET /api/tasks?status=`; frontend filter | L2; L5 (request carries param) | | |
| FR-25 | Assigner can filter the list by assignee. | Assigner can | `GET /api/tasks?assigneeId=`; frontend filter | L2; L5 | | |
| FR-26 | Assigner can change the status of any task (to any status). | Assigner can + assumption A-02 | `PATCH /api/tasks/{id}/status` | L1 state machine; L2 | | |
| FR-27 | The assignee picker offers only users with the `assignee` role; the backend rejects any other user. | Derived from "exactly one assignee" + roles | `UserService` (Keycloak admin API) + validation | L2 (non-assignee → 400) | | |

### 1.4 Assignee capabilities

| ID | Requirement | Source | Planned component | Planned test | Code | Test |
|---|---|---|---|---|---|---|
| FR-30 | Assignee sees only their own tasks. | Assignee can | see FR-11 | L2; L4 | | |
| FR-31 | Assignee sees task details: title, description, priority, due date, who assigned it. | Assignee can | `GET /api/tasks/{id}`; details modal | L2; L5 | | |
| FR-32 | Assignee can change the status of their own tasks (within the allowed transitions). | Assignee can | `PATCH /api/tasks/{id}/status` + ownership check | L1; L2; L5 status flow | | |
| FR-33 | Assignee cannot create, edit, delete or assign tasks. | Assignee cannot | `@PreAuthorize("hasRole('ASSIGNER')")` on those operations; UI hides controls | L2 matrix (403); L4; L3 visibility; L5 | | |
| FR-34 | Assignee cannot see or change other users' tasks (response 404, not 403, to avoid ID enumeration). | Assignee cannot + SEC-05 | ownership check in `TaskService` | L2 matrix (foreign → 404); L4 | | |

### 1.5 Statuses and rules

| ID | Requirement | Source | Planned component | Planned test | Code | Test |
|---|---|---|---|---|---|---|
| FR-40 | Statuses are TODO, IN_PROGRESS, DONE, BLOCKED. | Statuses | `TaskStatus` enum; DB check constraint | L1 | | |
| FR-41 | Assignee transitions: TODO→IN_PROGRESS, IN_PROGRESS→DONE, IN_PROGRESS→BLOCKED, BLOCKED→IN_PROGRESS. Anything else → 409 with a clear message. | Statuses + A-02, A-03 | `TaskStatus.canTransition(from, to, role)` | L1 every (from,to,role); L2 409; L4 | | |
| FR-42 | The status dropdown shows only the transitions allowed for the current role and status. | Derived (UI clarity) | backend `allowedTransitions` field in task DTOs (from `TaskStatus.canTransition`); frontend status select | L2; L3 | | |
| FR-43 | Each task has exactly one assignee (required, non-null). | Rules | DB `NOT NULL` FK; bean validation | L2 (missing assignee → 400) | | |
| FR-44 | New tasks start in status TODO (client cannot choose). | Rules | `TaskService.create` | L2; L5 | | |
| FR-45 | The UI clearly shows when a task is overdue (row highlight + "Overdue" badge). Overdue = `dueDate < today (Europe/Athens) AND status != DONE`, computed by the backend. | Rules + A-01 | backend `OverduePolicy` with `Clock`; frontend badge | L1 (past, today, DONE); L3 badge; L5 | | |

---

## 2. Non-functional requirements

| ID | Requirement | Source | Planned component | Planned test | Code | Test |
|---|---|---|---|---|---|---|
| NFR-01 | Frontend is Angular. | Tech | `frontend/` | L3, L7 build | | |
| NFR-02 | Backend is a Java Spring Boot REST API. | Tech | `backend/` (Spring Boot 3.5, Java 21) | L1, L2 | | |
| NFR-03 | Database is PostgreSQL. | Tech | postgres service; Flyway migrations | L2 Testcontainers | | |
| NFR-04 | Authentication via Keycloak (OAuth2/OIDC). | Tech | realm `northwind`; resource server; frontend OIDC | L4, L5 | | |
| NFR-05 | Two Keycloak realm roles: `assigner` and `assignee`. | Tech | `keycloak/northwind-realm.json` | L4 token check in global setup | | |
| NFR-06 | At least 1 assigner and 2 assignee test users (we ship alice; bob, carol, dave). | Tech | realm JSON users | L4/L5 log in as each | | |
| NFR-07 | Realm configuration is imported automatically at startup, no admin-console clicks. | Tech | `start-dev --import-realm` + mount | L7 compose job (fresh volume) | | |
| NFR-08 | One `docker-compose.yml` with services postgres, keycloak, backend, frontend. | Docker | `docker-compose.yml` | L7 | | |
| NFR-09 | The whole app starts with exactly `docker compose up --build`, with zero manual steps. | Docker | compose healthchecks + `depends_on: service_healthy` | L7 `up --build --wait`; P9.1 fresh clone | | |
| NFR-10 | Backend and frontend each have their own Dockerfile. | Docker | `backend/Dockerfile`, `frontend/Dockerfile` | L7 | | |
| NFR-11 | Proper error handling: consistent RFC 9457 Problem Details, no stack traces. | Evaluation | `common/error/GlobalExceptionHandler` | L2 ProblemDetail shape; L4 | | |
| NFR-12 | Proper validation: title 1–200, description ≤ 5000, priority enum, due date and assignee required, comment ≤ 2000; field errors returned and shown inline in forms. | Evaluation + design §2 | bean validation; frontend form error mapping | L1/L2; L3; L4 | | |
| NFR-13 | Concurrent edits do not silently overwrite each other (optimistic locking → 409). | Design decision | `@Version` on `Task` | L2 | | |
| NFR-14 | Clean, organized, readable code; layered by feature. | Evaluation | package-by-feature; lint | L6 lint; P7.5 review | | |
| NFR-15 | Times stored as UTC instants (`timestamptz`); due dates are dates; business time zone configurable (default Europe/Athens). | Design decision | `Instant`, `LocalDate`, `app.time-zone` | L1 | | |

## 3. Security requirements

| ID | Requirement | Source | Planned component | Planned test | Code | Test |
|---|---|---|---|---|---|---|
| SEC-01 | Permissions are enforced in the backend, never only in the UI. | Evaluation ("permissions enforced in the backend") | `@PreAuthorize` + service ownership checks | L2 matrix; L4 | | |
| SEC-02 | Every `/api/**` request needs a valid bearer token; missing/invalid/expired → 401. | Derived | Spring resource server | L2; L4 | | |
| SEC-03 | Tokens are validated for signature, expiry, issuer (public URL) and audience `task-manager-backend`. | Design (issuer pitfall) | `SecurityConfig` JWT decoder | L2 (wrong aud/iss → 401); L4 tampered | | |
| SEC-04 | Function-level authorization: assigner-only endpoints return 403 to assignees (OWASP API5). | Derived | `@PreAuthorize` | L2; L4 | | |
| SEC-05 | Object-level authorization: assignees get 404 for tasks, history and comments that are not theirs (OWASP API1 BOLA). | Derived | `TaskService.findAccessible` | L2; L4 | | |
| SEC-06 | Server never trusts client-sent `createdBy`, `createdAt`, `status` on create, or `assigneeId` filter for assignees. | Design | DTOs without those fields; service logic | L2; L4 IDOR via filter | | |
| SEC-07 | Frontend uses Authorization Code + PKCE (S256); public client has exact redirect URIs, no implicit and no password grant. | RFC 9700 / RFC 7636 | realm client config; OIDC lib config | L5 real login; realm JSON review | | |
| SEC-08 | Tokens kept in sessionStorage/memory (never localStorage); bearer token sent only to `/api`. | Design | OIDC storage config; interceptor | L3 interceptor spec | | |
| SEC-09 | Least privilege: backend service account has only `view-users`; Keycloak and app use separate DB users and databases. | Design | realm JSON; postgres init script | L4 (assignee list works); review | | |
| SEC-10 | Security headers on the frontend (CSP, X-Content-Type-Options, Referrer-Policy, frame-ancestors). | Design | `frontend/nginx.conf` | L4 header assertions | | |
| SEC-11 | Containers run as non-root; images pinned to exact versions. | Design | Dockerfiles; compose | L6 Trivy; review | | |
| SEC-12 | No secrets committed; `.env` ignored; random per-installation secrets. | Git rules | `docker/secrets/init-secrets.sh`, `.env.example` | P9.2 gitleaks; L6 | | |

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
| BON-01 | Unit and integration tests. | Must (L1, L2, L4) / Should (L3, L5) | `backend/src/test`, `frontend/**/*.spec.ts`, `e2e/` | CI | | |
| BON-02 | Swagger / OpenAPI with OAuth2 PKCE login in Swagger UI; spec exported to `docs/openapi.json`. | Should | springdoc config | L2 (`/v3/api-docs` reachable); L4 | | |
| BON-03 | Status-change history (who, from, to, when), including creation; written in the same transaction. | Should | `history` package; `GET /api/tasks/{id}/history` | L2; L5 | | |
| BON-04 | Comments on tasks (assigner on any task, assignee only on own tasks, 404 otherwise). | Should | `comment` package; `GET/POST /api/tasks/{id}/comments` | L2; L4; L5 | | |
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
