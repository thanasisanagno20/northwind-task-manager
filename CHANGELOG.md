# Changelog

All notable changes to this project are listed here. The format follows [Keep a Changelog](https://keepachangelog.com/),
and the project uses [Semantic Versioning](https://semver.org/).

## [1.1.0] - 2026-12-13

### Added
- Browser end-to-end tests (Playwright, 15 tests) in `e2e/`, run in CI.
- User manual with screenshots (`docs/user-manual.md`).
- CI: image vulnerability scan (Trivy) and Markdown link check; `scripts/qa.ps1` runs all checks on Windows.

### Security
- Patched HIGH and CRITICAL vulnerabilities: nginx 1.31.7, Tomcat 10.1.63, PostgreSQL JDBC 42.7.12, Jackson 2.21.7 and
  newer Alpine packages. Two Spring Web MVC advisories that do not apply to a REST API are accepted (ADR-020).

## [1.0.0] - 2026-12-12

First release: the complete Northwind Task Manager, started with one command (`docker compose up --build`).

### Added
- Two pages: Keycloak login (Authorization Code + PKCE) and the task list with create, edit, details and delete dialogs.
- Roles: assigners see and manage all tasks; assignees see only their own and move them along the allowed status flow.
- Backend REST API (Spring Boot 3.5, Java 21) with backend-enforced permissions, optimistic locking (409 on a stale version)
  and RFC 9457 problem responses.
- Status history (written in the same transaction as the change) and task comments.
- Overdue detection in the business time zone (Europe/Athens).
- Demo data and four demo users; Swagger UI with a real sign-in; exported OpenAPI file (`docs/openapi.json`).
- Tests: 260 backend and 138 frontend tests, plus an API security suite (33 checks) against the running stack.
- CI (backend, frontend, full stack with the security suite, secret scan) and Dependabot updates.
- Documentation: README, architecture, decisions (ADRs), API contract, traceability matrix, operations guide.

### Security
- No credential is stored in the repository: a one-shot `secrets-init` service generates random ones on the first start.
- Containers run with read-only filesystems, dropped capabilities, `no-new-privileges` and memory limits; ports are bound to `127.0.0.1`.
