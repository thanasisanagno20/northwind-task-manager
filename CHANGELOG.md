# Changelog

All notable changes to this project are listed here. The format follows [Keep a Changelog](https://keepachangelog.com/),
and the project uses [Semantic Versioning](https://semver.org/).

## [1.0.0] - Unreleased (date is set when the tag is created)

First release: the complete Northwind Task Manager, started with one command (`docker compose up --build`).

### Added
- Two pages: Keycloak login (Authorization Code + PKCE) and the task list with create, edit, details and delete dialogs.
- Roles: assigners see and manage all tasks; assignees see only their own and move them along the allowed status flow.
- Backend REST API (Spring Boot 3.5, Java 21) with backend-enforced permissions, optimistic locking (409 on a stale version)
  and RFC 9457 problem responses.
- Status history (written in the same transaction as the change) and task comments.
- Overdue detection in the business time zone (Europe/Athens).
- Demo data and four demo users; Swagger UI with a real sign-in; exported OpenAPI file (`docs/openapi.json`).
- Tests: 260 backend and 162 frontend tests, plus an API security suite (33 checks) against the running stack.
- CI (backend, frontend, full stack with the security suite, secret scan) and Dependabot updates.
- Documentation: README, architecture, decisions (ADRs), API contract, traceability matrix, operations guide.

### Security
- No credential is stored in the repository: a one-shot `secrets-init` service generates random ones on the first start.
- Containers run with read-only filesystems, dropped capabilities, `no-new-privileges` and memory limits; ports are bound to `127.0.0.1`.
