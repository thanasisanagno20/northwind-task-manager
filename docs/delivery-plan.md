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
- [x] P3.1 Spring Boot scaffold *(Must)*
- [x] P3.2 Security configuration *(Must)*
- [x] P3.3 Schema & persistence *(Must)*
- [x] P3.4 User sync *(Must)*
- [x] P3.5 Task domain rules *(Must)*
- [x] P3.6 Task API with authorization *(Must)*
- [x] P3.7 Error handling & validation *(Must)* — gate passed: L2 green (260 backend tests)

## Phase 4 — Backend extensions
- [x] P4.1 Status history *(Should)*
- [x] P4.2 Comments *(Should)*
- [x] P4.3 OpenAPI / Swagger *(Should)*
- [x] P4.4 Demo data seeding *(Must)* — gate passed: all backend tests green (demo data is off by default; compose turns it on)

## Phase 5 — Frontend
- [x] P5.1 Angular scaffold *(Must)*
- [x] P5.2 Authentication *(Must)*
- [x] P5.3 API client & models *(Must)*
- [x] P5.4 Task list *(Must)*
- [x] P5.5 Filters *(Must)*
- [x] P5.6 Task modals *(Must)*
- [x] P5.7 Details, history, comments *(Should)*
- [x] P5.8 Frontend unit tests *(Should)* — gate passed: lint, 138 unit tests and production build green

## Phase 6 — Integration & containerization
- [x] P6.1 Backend image *(Must)*
- [x] P6.2 Frontend image ‖ *(Must)*
- [x] P6.3 Full compose wiring *(Must)* — gate passed: `down -v` → `up --build --wait` healthy, both roles usable (checked with the P6 gate script)

## Phase 7 — Automated QA & hardening
- [x] P7.1 API security suite L4 *(Must)* — `scripts/api-security-suite.mjs`, 33 checks against the running stack, all green
- [ ] P7.2 E2E UI suite L5 *(Should)*
- [x] P7.3 CI pipeline *(Must)* — `.github/workflows/ci.yml`; first run on PR #5 (2026-12-11): backend, frontend and stack jobs all green (4 min)
- [x] P7.5 Full review pass *(Must)* — CI green on `main` (run of d4e061c); both high findings of the code review are fixed (secrets, seed default); remaining findings are medium-low and recorded with reasons in the review note

## Phase 8 — Documentation
- [x] P8.1 README *(Must)* — quick start, logins, architecture, assumptions, production notes, troubleshooting
- [x] P8.2 Developer docs *(Should)* — `docs/developer-guide.md`, `CONTRIBUTING.md`
- [ ] P8.3 User manual with hand-taken screenshots *(Should)*
- [ ] P8.4 Documentation review *(Should)*
- [x] P8.5 Traceability closure *(Must)* — Code and Test columns filled for every FR, NFR, SEC and BON row; L5 rows say "not implemented"

## Phase 9 — Release
- [x] P9.1 Fresh-clone release check *(Must)* — clone of `fix/secrets-and-safe-defaults` from GitHub: `docker compose up --build --wait` healthy, realm and frontend answer, API security suite 33/33 (2026-12-11)
- [x] P9.2 History audit *(Must)* — 88 commits, one author, no attribution lines, no "fix/update/wip" subjects; the 9 old demo values were scrubbed from all branches and force-pushed (2026-12-11); GitHub keeps them under refs/pull/* until support purges them; gitleaks 8.24.3 over all branches in CI (PR #6): 91 commits, no leaks
- [~] P9.3 Tag `v1.0.0`, release notes, repo public (ask first) *(Must)* — tag and GitHub release on 2026-12-12; the repository stays private until the owner makes it public

## Second pass (Could, after v1.0.0)
- [~] P7.4 Dependency, image and secret scanning (L6) — gitleaks job in CI and Dependabot added; image scan (Trivy) not added
- [x] `docs/operations.md`
- [ ] Automatic user-manual screenshots
- [x] `CONTRIBUTING.md`, `CHANGELOG.md`
- [ ] Markdown link check in CI
- [ ] `scripts/qa.ps1`
- [ ] Re-run P9.1, tag `v1.1.0`

> Status 2026-12-10: Phases 0–6 are done. Code-review fixes (secrets, safe defaults, assignee paging, version on PATCH status,
> nginx hardening) are on branch `fix/secrets-and-safe-defaults`, not pushed yet. Next: Phase 7.
