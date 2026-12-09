# Northwind Task Manager — frontend

Angular 22 single-page application (standalone components, signals, zoneless change detection,
Angular Material). It logs in against Keycloak with Authorization Code + PKCE and talks to the
backend through same-origin `/api` requests.

| Command | Purpose |
|---|---|
| `npm start` | Dev server on <http://localhost:4200>, proxying `/api` to `http://localhost:8081` (`proxy.conf.json`) |
| `npm run lint` | ESLint (angular-eslint, including template accessibility rules) |
| `npm test -- --watch=false` | Unit tests (Vitest via `@angular/build:unit-test`) |
| `npm run build` | Production build into `dist/frontend/browser` |

The dev server must run on port 4200: it is the only redirect URI registered for the
`task-manager-frontend` Keycloak client.
