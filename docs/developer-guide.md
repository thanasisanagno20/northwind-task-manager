# Developer guide

A short tour for someone who has to change this code. Background: `docs/architecture.md`; decisions: `docs/decisions.md`.

## Layout
```
backend/   Spring Boot API (package com.northwind.taskmanager, one package per feature)
frontend/  Angular app (src/app/core = API + auth, features/tasks = the task page, shared = header, badges, pipes)
keycloak/  realm definition imported at start (users and passwords are placeholders filled at runtime)
docker/    secrets-init, Keycloak wrapper and PostgreSQL init scripts
e2e/       browser tests (Playwright) and the manual screenshot generator
scripts/   API security suite, Markdown link check, qa.ps1
docs/      architecture, ADRs, API contract, traceability, operations
```

## Backend packages
| Package | Responsibility |
|---|---|
| `security` | JWT validation (issuer, audience), role mapping, 401/403 problem responses, the `Caller` of each request |
| `user` | mirror of Keycloak users (`app_user`), assignee list from the Keycloak Admin API with a cache |
| `task` | task entity, status rules (`TaskStatus`), overdue rule (`OverduePolicy`), service, controller, filters |
| `history` | status changes, written in the same transaction as the change |
| `comment` | comments on tasks |
| `common` | problem details (RFC 9457), validation, time zone and clock, OpenAPI |
| `seed` | demo data, off unless enabled |

## How a request flows
1. nginx forwards `/api/**` to the backend; the Angular interceptor adds the bearer token.
2. `SecurityConfig` validates the JWT; `CallerSyncFilter` mirrors the user; `@PreAuthorize` checks the role.
3. `TaskService` checks ownership (a foreign task is a 404), applies the rules and saves in one transaction.
4. Errors become problem+json through `GlobalExceptionHandler`. Check order: 401, 403, 400, 404, 409.

## Adding an endpoint (checklist)
1. Request/response records and validation annotations in the feature package.
2. Controller method with `@PreAuthorize`; the rule in the service, not in the controller.
3. Integration test in the matching `*IntegrationTest` (include the 401, 403 and 404 cases) and a unit test for new rules.
4. Update `docs/api-contract.md`, regenerate `docs/openapi.json`, add a row to `docs/requirements-traceability.md`.
5. Frontend: method in `core/api/*-api.ts`, a spec, and the UI; keep the error mapping to form fields.

## Running pieces without Docker for the app
Start only the infrastructure with the dev override, then run the backend (`./mvnw spring-boot:run`) and the frontend (`npm start`).
The settings the backend needs are the `environment` block of the `backend` service in `docker-compose.yml`.

## Browser tests and manual screenshots
With the stack running, in `e2e/`: `npm test`, or `npm run manual-screenshots` to redraw `docs/images/manual/`
(start from a fresh stack for tidy pictures). `E2E_CHANNEL=msedge` uses the installed Edge instead of Chromium.

## Conventions
Conventional Commits, merge commits (no squash), a comment on every new line, tests with every behaviour change. See `CONTRIBUTING.md`.
