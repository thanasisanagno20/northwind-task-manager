# API contract (v1)

Agreed contract between frontend and backend. Once the backend exposes OpenAPI, the generated
`docs/openapi.json` is authoritative and this file is kept only as the design record.

## Conventions
- Base path `/api`; JSON (`application/json`); errors `application/problem+json` (RFC 9457).
- Every request needs `Authorization: Bearer <access token>` issued by realm `northwind` with audience
  `task-manager-backend`. Missing/invalid/expired → **401**.
- Ids: task/comment/history ids are numbers (`int64`); user ids are Keycloak `sub` UUID strings.
- Timestamps: ISO-8601 UTC instants (`2026-12-09T13:59:13.001Z`). Dates: `YYYY-MM-DD`.
- Enums: `Priority = LOW | MEDIUM | HIGH`; `TaskStatus = TODO | IN_PROGRESS | BLOCKED | DONE`; `Role = ASSIGNER | ASSIGNEE`.
- Unknown JSON properties in requests are ignored (so client-sent `createdBy`, `createdAt`, `status` on create have no effect).

## Shared schemas

```jsonc
// UserRef
{ "id": "6f1c…uuid", "username": "bob", "fullName": "Bob Brown" }

// CurrentUser  (GET /api/me)
{ "id": "…", "username": "alice", "fullName": "Alice Anderson", "role": "ASSIGNER" }

// TaskSummary  (list rows)
{
  "id": 42,
  "version": 3,                         // optimistic lock; send it back on PUT and PATCH status
  "title": "Prepare sprint review deck",
  "status": "IN_PROGRESS",
  "priority": "HIGH",
  "dueDate": "2026-12-12",
  "overdue": false,
  "assignee": { UserRef },
  "createdBy": { UserRef },
  "createdAt": "2026-12-09T10:15:00Z",
  "allowedTransitions": ["DONE", "BLOCKED"]   // computed for the caller's role
}

// TaskDetails  (single task) = TaskSummary + 
{ "description": "…", "updatedAt": "…", "version": 3 }

// StatusHistoryEntry
{ "id": 7, "fromStatus": null, "toStatus": "TODO", "changedBy": { UserRef }, "changedAt": "…" }

// Comment
{ "id": 3, "author": { UserRef }, "body": "Waiting for the logo files.", "createdAt": "…" }
```

## Endpoints

### `GET /api/me`
Current user from the token (and upserted into `app_user`). Roles: any authenticated user.
- 200 `CurrentUser` · 401 · 403 if the user has neither role.

### Check order (all endpoints)
401 token → 403 role (enforced in the security filter chain, before body binding) → 400 body/params → 404 object →
409 state/version. Ownership is checked before the status transition, so a 409 never describes a foreign task.
On `PUT /api/tasks/{id}` the "valid assignee" rule (400) needs the stored task and a Keycloak lookup, so it runs last:
body validation (400) → 404 lookup → 409 stale `version` → 400 invalid assignee. Keycloak is only asked when the
assignee actually changes, and never while a database transaction is open.

### `GET /api/users/assignees`
Users with realm role `assignee`, excluding the caller, sorted by full name. Roles: **assigner**.
- 200 `UserRef[]` · 401 · 403 (assignee) · 503 if Keycloak Admin API is unavailable (problem type `keycloak-unavailable`).

### `GET /api/tasks?status={TaskStatus}&assigneeId={uuid}`
List tasks, newest first (`createdAt DESC`, tie-break `id DESC`). Roles: assigner, assignee.
- Assigner: all tasks; optional filters `status`, `assigneeId` (combined with AND).
- Assignee: only tasks assigned to the caller; `status` filter allowed; `assigneeId` is **ignored** (results stay scoped to the caller).
- 200 `TaskSummary[]` · 400 invalid enum/uuid · 401.

### `GET /api/tasks/{id}`
- 200 `TaskDetails` · 401 · 404 (missing, or assignee and not own task).

### `POST /api/tasks`
Roles: **assigner**. Body:
```json
{ "title": "string 1..200", "description": "string ≤5000 | null", "priority": "HIGH",
  "dueDate": "2026-12-20", "assigneeId": "uuid of a user with role assignee" }
```
Server sets `status = TODO`, `createdBy = caller`, `createdAt = now`, writes history (`null → TODO`).
- Required: `title`, `priority`, `dueDate`, `assigneeId`. `title` is trimmed and must not be blank; a blank
  `description` becomes `null`; lengths are counted in characters after trimming.
- `assigneeId` must be a user with role `assignee` and must not be the caller ("cannot assign a task to yourself").
- 201 `TaskDetails` + `Location: /api/tasks/{id}` · 400 field errors · 401 · 403 · 503 `keycloak-unavailable`.
- `dueDate` in the past is allowed (lead may record a late task; it shows as overdue); years after 9999 are rejected.

### `PUT /api/tasks/{id}`
Roles: **assigner**. Full update of editable fields; reassigning = new `assigneeId`. Status is not changed here.
```json
{ "title": "…", "description": "…", "priority": "LOW", "dueDate": "2026-12-20",
  "assigneeId": "uuid", "version": 3 }
```
- Same field rules as POST; `version` is required. The assignee check runs only if `assigneeId` changes.
  A `status` sent in the body is ignored (use PATCH).
- 200 `TaskDetails` · 400 · 401 · 403 · 404 · 409 `version` stale (problem type `concurrent-modification`) · 503.

### `DELETE /api/tasks/{id}`
Roles: **assigner**. Deletes the task with its history and comments. No version check; a repeated DELETE returns 404.
- 204 · 401 · 403 · 404.

### `PATCH /api/tasks/{id}/status`
Roles: assigner (any transition), assignee (own tasks, allowed transitions only).
```json
{ "status": "IN_PROGRESS", "version": 3 }
```
`version` is required, like on PUT: the status change is applied only if nobody changed the task since the caller
loaded it (otherwise a stale screen would silently overwrite a newer change).
Check order: 401 → 403 → 400 → 404 → 409 stale `version` → 409 transition.
- 200 `TaskDetails` · 400 missing/invalid status or missing `version` · 401 · 404 · 409 transition not allowed (problem type
  `invalid-status-transition`, `detail` names current status and allowed targets; same status counts as not allowed,
  so a blind retry after a lost response also gets 409) · 409 `concurrent-modification` (stale `version`).
- PATCH with plain `application/json` is deliberate: the body is a command on a sub-resource, not a merge patch.

### `GET /api/tasks/{id}/history`
Oldest first. Roles: assigner, assignee (own task).
- 200 `StatusHistoryEntry[]` · 401 · 404.

### `GET /api/tasks/{id}/comments`
Oldest first. Roles: assigner, assignee (own task).
- 200 `Comment[]` · 401 · 404.

### `POST /api/tasks/{id}/comments`
Roles: assigner (any task), assignee (own task).
```json
{ "body": "string 1..2000 (trimmed, not blank)" }
```
- 201 `Comment` (no `Location` header: comments have no individual resource) · 400 · 401 · 404.

## Error model (RFC 9457)

```json
{
  "type": "https://northwind.example/problems/validation-error",
  "title": "Validation failed",
  "status": 400,
  "detail": "The request contains invalid fields.",
  "instance": "/api/tasks",
  "errors": [
    { "field": "title", "message": "must not be blank" },
    { "field": "assigneeId", "message": "must be a user with the assignee role" }
  ]
}
```

| Status | `type` suffix | When |
|---|---|---|
| 400 | `validation-error` | Bean validation, malformed JSON, bad enum/uuid/date in body or query (field name filled in), invalid assignee |
| 405 / 406 / 415 | `method-not-allowed` / `not-acceptable` / `unsupported-media-type` | Spring MVC defaults, rendered as problem+json |
| 401 | `unauthenticated` | Missing/invalid/expired token (body from the resource-server entry point) |
| 403 | `forbidden` | Role not allowed for the operation |
| 404 | `not-found` | Task missing or not visible to the caller |
| 409 | `invalid-status-transition` / `concurrent-modification` | State machine / optimistic lock |
| 503 | `keycloak-unavailable` | Admin API unreachable when listing assignees |
| 500 | `internal-error` | Unexpected; generic message, details only in server logs |

Extra problem properties:
- `invalid-status-transition` also carries `currentStatus` and `allowedTransitions`, so the client can refresh its menu.
- `internal-error` carries a `correlationId` that matches the server log line; nothing else about the failure is exposed.

Unknown paths under `/api` return `not-found`. Text lengths (title, description, comment body) are counted in Unicode
code points, the same way PostgreSQL `char_length` counts them.

The `type` URIs are identifiers, not resolvable links (documented in `docs/api.md`).

## Health and docs (not under `/api`, no auth)
- `GET /actuator/health` — `{"status":"UP"}` only (no details).
- `GET /v3/api-docs`, `GET /swagger-ui.html` — OpenAPI. Swagger UI logs in with Authorization Code + PKCE
  (`use-pkce-with-authorization-code-grant=true`) via a separate public client `task-manager-swagger` whose only redirect
  URI is `http://localhost:8081/swagger-ui/oauth2-redirect.html` (web origin `http://localhost:8081`), so the SPA client
  keeps only its own redirect URIs and nginx's strict CSP does not have to allow Swagger UI's inline styles.
