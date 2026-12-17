# How it works

A short tour of what Northwind Task Manager does and what happens behind each action. For installation see the
[README](../README.md), for screenshots the [user manual](user-manual.md), and for the reasons behind the design the
[decisions](decisions.md).

## The problem and the answer

A team of about 15 people hands out work through chat and a wall board, and tasks get forgotten. The application keeps
every task in one list, with one person responsible for it, a priority, a due date and a status.

| Role | Sees | Can do |
|---|---|---|
| **Assigner** (team lead) | all tasks | create, edit, reassign, delete, filter, change any status |
| **Assignee** (team member) | only their own tasks | read details, move the status forward, comment |

## The parts

```mermaid
flowchart TD
    U[Browser] --> N[nginx: serves Angular, forwards /api]
    U --> K[Keycloak: sign-in and roles]
    N --> B[Spring Boot API: rules and permissions]
    B --> P[(PostgreSQL: tasks, history, comments)]
    B --> K
```

A fifth, short-lived container creates random passwords on the first start, so none is stored in the repository.

## Signing in

```mermaid
flowchart TD
    A[Open the application] --> B[Redirect to the Keycloak sign-in page]
    B --> C[The user types the password in Keycloak]
    C --> D[Keycloak returns a one-time code]
    D --> E[The application exchanges the code for tokens, with PKCE]
    E --> F[Every API call carries the access token]
```

The application never sees the password. The API accepts a token only if its signature, issuer, audience and expiry
are correct, and it reads the role from the token.

## What happens on every request

```mermaid
flowchart TD
    R[Request] --> T{Valid token?}
    T -->|no| E401[401]
    T -->|yes| O{Role allowed?}
    O -->|no| E403[403]
    O -->|yes| V{Input valid?}
    V -->|no| E400[400 with the wrong fields]
    V -->|yes| F{Task visible to this user?}
    F -->|no| E404[404]
    F -->|yes| S{Allowed step and current version?}
    S -->|no| E409[409]
    S -->|yes| OK[Done]
```

The user interface hides what a role cannot do, but the decision is always taken by the API. A task that belongs to
somebody else is answered with 404, so its existence is not revealed. Errors use the `ProblemDetail` format (RFC 9457).

## The life of a task

```mermaid
flowchart TD
    A[To do] --> B[In progress]
    B --> C[Done]
    B --> D[Blocked]
    D --> B
```

These are the steps open to an assignee. An assigner may set any status, for example to reopen a finished task.
A task is **overdue** when its due date is before today (Europe/Athens) and it is not done.

## Three things that protect the data

- **One source for the rules.** The allowed status steps are written once, in `TaskStatus`. The API also tells the
  user interface which steps to offer.
- **No silent overwrites.** Every task has a version number. A change based on an old version gets 409, and the list is
  loaded again.
- **History cannot drift.** The status change and its history line are saved in the same database transaction.

## What is stored

```mermaid
flowchart TD
    U[app_user: people seen in Keycloak] --> T[task]
    T --> H[task_status_history: who moved it, and when]
    T --> C[task_comment]
```

Keycloak owns the accounts and passwords. The application keeps only an identifier and a name, to show who a task
belongs to. Deleting a task also deletes its history and comments.

## Where to look in the code

| Question | File |
|---|---|
| Who may call what | [SecurityConfig.java](../backend/src/main/java/com/northwind/taskmanager/security/SecurityConfig.java) |
| How a token is checked | [JwtDecoderConfig.java](../backend/src/main/java/com/northwind/taskmanager/security/JwtDecoderConfig.java) |
| Task actions and ownership | [TaskService.java](../backend/src/main/java/com/northwind/taskmanager/task/TaskService.java) |
| Status rules | [TaskStatus.java](../backend/src/main/java/com/northwind/taskmanager/task/TaskStatus.java) |
| Sign-in in the browser | [auth.service.ts](../frontend/src/app/core/auth/auth.service.ts) |
| The main page | [task-list-page.ts](../frontend/src/app/features/tasks/task-list-page.ts) |
