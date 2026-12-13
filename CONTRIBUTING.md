# Contributing

## Workflow
1. Create a branch from `main`: `feat/<topic>`, `fix/<topic>`, `docs/<topic>` or `chore/<topic>`.
2. Make small, logical commits. Use [Conventional Commits](https://www.conventionalcommits.org/):
   `feat(task): ...`, `fix(security): ...`, `docs: ...`, `test: ...`, `ci: ...`. Describe what changed and why; avoid messages such as "fix" or "update".
3. Open a pull request. CI must be green (backend, frontend, stack, docs, secrets).
4. Merge with a merge commit or a rebase. Do not squash: the small commits are part of the history.

## Rules
- Never commit secrets, `.env` files, `node_modules` or `target`. Passwords are generated at runtime (see ADR-019).
- Every new line of code gets an explanatory comment, so the code can be read and explained by a newcomer.
- Permissions are enforced in the backend; the UI only reflects them.
- A behaviour change comes with a test, and a decision with consequences comes with an ADR in `docs/decisions.md`.

## Running the checks locally
```bash
# Backend (Docker must run: the integration tests start PostgreSQL with Testcontainers)
cd backend && ./mvnw verify

# Frontend
cd frontend && npm ci && npm run lint && npm test -- --watch=false && npm run build

# API security suite (start the stack first)
docker compose up --build --wait
node scripts/api-security-suite.mjs

# Browser tests against the same stack
cd e2e && npm ci && npx playwright install chromium && npm test
```

On Windows, `scripts\qa.ps1` runs all of these, the link check and the image scan.
