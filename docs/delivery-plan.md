# Delivery plan

Phases run in strict order. A phase gate needs its **Must** tasks done; **Should** tasks must be done before the
release gate; **Could** tasks start only after `v1.0.0`. `‖` = may run in parallel with the previous `‖` task.
Requirement IDs refer to [requirements-traceability.md](requirements-traceability.md).

## Phase 0 — Inception & requirements
- [x] P0.1 Environment check *(Must)* — Docker 29.10.1 (engine verified with a test container), Compose v5.8.1, git identity, gh 2.106.1 logged in (repo + workflow scopes), Node 26 (frontend builds use pinned `node:24` image), Java 25.
- [x] P0.2 Requirements baseline *(Must)* — `docs/requirements-traceability.md`
- [x] P0.3 Scope & assumptions *(Must)* — same file, sections 7–8
- [x] **Gate:** user confirmed P0.2–P0.3 (2026-12-09), including A-02/A-03 and A-05

## Phase 1 — Research & architecture
- [x] P1.1 Technology research *(Must)* — `docs/research-notes.md`
- [x] P1.2 Architecture & ADRs ‖ *(Must)* — `docs/architecture.md`, `docs/decisions.md` (ADR-014/015 decided by user: Boot 3.5.16, angular-oauth2-oidc)
- [x] P1.3 API contract *(Must)* — `docs/api-contract.md`; review: 3 blockers + 8 should-fix applied

## Phase 2 — Repository & infrastructure
- [x] P2.1 Repository bootstrap *(Must)* — private repo created, `main` pushed (user approved 2026-12-09)
- [x] P2.2 Database service *(Must)* — two databases, two least-privilege roles, cross-access denied (verified)
- [x] P2.3 Keycloak realm & service *(Must)* — gate passed: 4 users log in via real PKCE form flow; tokens carry
  `iss=http://localhost:8080/realms/northwind`, `aud=task-manager-backend`, correct role; password grant rejected;
  missing PKCE and foreign redirect URI rejected; service account lists users with `view-users` only (ADR-018: Option A accepted)

## Phase 3 — Backend core
- [ ] P3.1 Spring Boot scaffold *(Must)*
- [ ] P3.2 Security configuration *(Must)*
- [ ] P3.3 Schema & persistence *(Must)*
- [ ] P3.4 User sync *(Must)*
- [ ] P3.5 Task domain rules *(Must)*
- [ ] P3.6 Task API with authorization *(Must)*
- [ ] P3.7 Error handling & validation *(Must)* — gate: L2 green, authz review sign-off

## Phase 4 — Backend extensions
- [ ] P4.1 Status history *(Should)*
- [ ] P4.2 Comments *(Should)*
- [ ] P4.3 OpenAPI / Swagger *(Should)*
- [ ] P4.4 Demo data seeding *(Must)* — gate: all backend tests green, review sign-off

## Phase 5 — Frontend
- [ ] P5.1 Angular scaffold *(Must)*
- [ ] P5.2 Authentication *(Must)*
- [ ] P5.3 API client & models *(Must)*
- [ ] P5.4 Task list *(Must)*
- [ ] P5.5 Filters *(Must)*
- [ ] P5.6 Task modals *(Must)*
- [ ] P5.7 Details, history, comments *(Should)*
- [ ] P5.8 Frontend unit tests *(Should)* — gate: lint/test/build green, review, accessibility pass

## Phase 6 — Integration & containerization
- [ ] P6.1 Backend image *(Must)*
- [ ] P6.2 Frontend image ‖ *(Must)*
- [ ] P6.3 Full compose wiring *(Must)* — gate: `down -v` → `up --build` all healthy, both roles usable

## Phase 7 — Automated QA & hardening
- [ ] P7.1 API security suite L4 *(Must)*
- [ ] P7.2 E2E UI suite L5 *(Should)*
- [ ] P7.3 CI pipeline *(Must)*
- [ ] P7.5 Full review pass *(Must)* — gate: CI green on `main`, zero open high findings

## Phase 8 — Documentation
- [ ] P8.1 README *(Must)*
- [ ] P8.2 Developer docs *(Should)*
- [ ] P8.3 User manual with hand-taken screenshots *(Should)*
- [ ] P8.4 Documentation review *(Should)*
- [ ] P8.5 Traceability closure *(Must)*

## Phase 9 — Release
- [ ] P9.1 Fresh-clone release check *(Must)*
- [ ] P9.2 History audit *(Must)*
- [ ] P9.3 Tag `v1.0.0`, release notes, repo public (ask first) *(Must)*

## Second pass (Could, after v1.0.0)
- [ ] P7.4 Dependency, image and secret scanning (L6)
- [ ] `docs/operations.md`
- [ ] Automatic user-manual screenshots
- [ ] `CONTRIBUTING.md`, `CHANGELOG.md`
- [ ] Markdown link check in CI
- [ ] `scripts/qa.ps1`
- [ ] Re-run P9.1, tag `v1.1.0`
