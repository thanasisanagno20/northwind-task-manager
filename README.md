# Northwind Task Manager

A small internal web application for a team of about 15 people. Team leads (**assigners**) create tasks and give
them to team members (**assignees**); everybody sees what state a task is in. Sign-in is handled by Keycloak, the
API is a Spring Boot service, the data lives in PostgreSQL, and the whole stack starts with one command.

| Part | Technology |
|---|---|
| Frontend | Angular 22 (standalone components, signals), Angular Material, `angular-oauth2-oidc` |
| Backend | Spring Boot 3.5, Java 21, Spring Security (OAuth2 resource server), Spring Data JPA, Flyway |
| Database | PostgreSQL 17 |
| Identity | Keycloak 26 (OpenID Connect, Authorization Code + PKCE) |
| Delivery | Docker Compose, nginx (serves the SPA and proxies `/api`) |

## Quick start

You need **Docker** (with Compose v2) and free ports `4200`, `8080` and `8081`. Nothing else has to be installed or configured.

```bash
docker compose up --build
```

When all four services are healthy, open <http://localhost:4200>.

### Demo logins

These are the test users. Their passwords are fixed **for this local demo only**.

| User | Password | Role | What the user can do |
|---|---|---|---|
| `alice` | `alice-demo` | assigner | sees all tasks; creates, edits, reassigns and deletes tasks; changes any status |
| `bob` | `bob-demo` | assignee | sees only their own tasks; moves them along the allowed status flow; comments on them |
| `carol` | `carol-demo` | assignee | the same as `bob` |
| `dave` | `dave-demo` | assignee | the same as `bob` |

All other secrets (databases, Keycloak administrator, client secret) are generated randomly on the first start.
The Keycloak admin console is at <http://localhost:8080> (user `admin`, password printed by `docker compose logs secrets-init`).
If you started an older version before, run `docker compose down -v` first so that the passwords above apply.
The interactive API documentation (Swagger UI, with a real sign-in) is at <http://localhost:8081/swagger-ui.html>.

### Start over

```bash
docker compose down -v
```

This deletes the database and the generated secrets; the next `up` creates new ones. Run it whenever the SQL migrations
change after the database was created (Flyway refuses to start on a changed migration).

## What the application does

* **Tasks** have a title, description, priority (low, medium, high), due date, status and one assignee. A task is
  *overdue* when its due date is before today (business time zone, Europe/Athens) and it is not done.
* **Status flow** for assignees: `TODO → IN_PROGRESS → DONE`, with `IN_PROGRESS ⇄ BLOCKED`. An assigner may set any status.
* **Filters** by status and assignee (the assignee filter is for assigners).
* **History** records every status change (who, from, to, when), written in the same transaction as the change.
* **Comments** on tasks (assigners on any task, assignees on their own).
* **Concurrency safety:** every edit and every status change carries the task `version`; a stale version gets `409`.
* **Demo data:** nine example tasks (including overdue, blocked and done ones) are loaded into an empty database.

## Architecture

```mermaid
flowchart TD
    U[Browser] -->|1. sign in with PKCE| K[Keycloak :8080]
    K -->|2. access token JWT| U
    U -->|3. page and /api calls| N[nginx + Angular :4200]
    N -->|4. /api with bearer token| B[Spring Boot :8081]
    B -->|5. keys JWKS and assignee list| K
    B -->|6. SQL| P[(PostgreSQL 17)]
    K -->|own data| P
```

* The browser talks to **one origin** (nginx), so no CORS configuration is needed.
* The backend never sees a password. It verifies the token signature, issuer, audience and expiry, and reads the role from `realm_access.roles`.
* Authorization has two layers: the role decides *which endpoints* (403), the ownership decides *which objects* (404 for foreign tasks).
* Check order on every request: `401` token → `403` role → `400` input → `404` object → `409` state or version.
* PostgreSQL holds two databases with two least-privilege roles, so Keycloak and the application cannot read each other's data.

## Project layout

```text
backend/    Spring Boot API, packaged by feature (task, user, comment, history, security, common, seed)
frontend/   Angular application and the nginx configuration
keycloak/   Realm definition imported at first start (northwind-realm.json)
docker/     Helper scripts: secret generation, Keycloak entrypoint, database creation
docs/       Design decisions (ADRs)
```

## Running the tests

```bash
# Backend: unit and integration tests; the integration tests start a real PostgreSQL with Testcontainers (Docker must run)
cd backend && ./mvnw verify          # add -Pcoverage for an HTML coverage report in target/site/jacoco

# Frontend: lint, unit tests, production build
cd frontend && npm ci && npm run lint && npm test -- --watch=false && npm run build
```

The backend has 260 tests and the frontend 138. The integration tests include a table of roles × endpoints × ownership,
tokens signed with real keys (wrong signature, issuer, audience, expired), and a rollback test for the status history.

## Developing without Docker for the app

```bash
docker compose -f docker-compose.yml -f docker-compose.dev.yml up postgres keycloak   # publishes PostgreSQL on 127.0.0.1:5432
cd backend && ./mvnw spring-boot:run                                                 # needs the settings from docker-compose.yml
cd frontend && npm start                                                              # port 4200, proxies /api to 8081
```

## Assumptions and design decisions

The brief leaves some points open. The decisions are written down with their reasons in
[docs/decisions.md](docs/decisions.md). The main assumptions:

* Due dates are date-only; overdue is computed by the backend so the UI and the API always agree.
* An assigner may set any status; an assignee follows only the listed flow and cannot reopen a finished task.
* The assignee list comes from Keycloak (users with the realm role `assignee`), read by a service account that may only view users. An assigner cannot assign a task to themselves.
* Requests for a task the caller may not see answer `404`, not `403`, so ids cannot be enumerated.
* Only the demo users' passwords are committed, on purpose; every other secret is random per installation (ADR-019).
* Keycloak runs in development mode and traffic is plain HTTP, because the demo must start with zero manual steps. This is a conscious demo choice; see "Production notes".
* The password grant is switched off for every client; even the tests sign in through the real PKCE login.

## Production notes

This repository is a demo, not a production deployment. Before real use:

* Serve everything over **HTTPS** (a reverse proxy with TLS, HSTS) and run Keycloak with `start` and a real hostname.
* Keep secrets in a secrets manager instead of generated files; rotate them.
* Unpublish port `8081` (it is only open for the Swagger UI) and keep `app.seed.enabled` and `app.api-docs.enabled` off (their defaults).
* Put the Keycloak address in runtime configuration instead of the built frontend and the nginx CSP.
* Add backups for PostgreSQL and monitoring.

## Future improvements

* Pagination and free-text search for the task list (out of scope for this release).
* Notifications (e-mail or in-app) for assignments and status changes.
* Recording reassignment in the history; editing and deleting comments.
* Move to Spring Boot 4, which also fixes two Spring MVC advisories that do not affect this REST API.
* Optional HTTPS overlay for the compose stack.

## Troubleshooting

| Symptom | Cause and fix |
|---|---|
| Port already in use | Another program uses `4200`, `8080` or `8081`. Stop it; the Keycloak redirect URIs fix these ports. |
| The backend fails with a Flyway checksum error | The database was created by older migrations. Run `docker compose down -v`. |
| Login page works but the app shows an error after login | Open <http://localhost:4200> (not `127.0.0.1`): the token issuer is `http://localhost:8080/realms/northwind`. |
| A demo password is rejected | The volume comes from an older version: run `docker compose down -v`, then start again. |
