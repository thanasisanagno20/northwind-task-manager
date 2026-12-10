# Frontend dependencies explained

`frontend/package.json` is plain JSON and cannot hold comments, so every library is explained here.
The backend libraries are commented inline in `backend/pom.xml`, and every `import` line in the Java and TypeScript
sources carries a one-line comment saying what the imported class or module is.

## Runtime dependencies (shipped to the browser)

| Package | What it is for |
|---|---|
| `@angular/core` | The framework core: components, signals, dependency injection. |
| `@angular/common` | Common building blocks (pipes, directives, the HTTP client lives in `common/http`). |
| `@angular/compiler` | Compiles templates in the browser-side runtime when needed. |
| `@angular/forms` | Reactive forms for the task form and the filters. |
| `@angular/platform-browser` | Starts the app in a browser and gives access to the DOM. |
| `@angular/router` | Pages, navigation and the login guard. |
| `@angular/material` | Ready-made accessible UI parts: buttons, dialogs, table, form fields, snack-bar. |
| `@angular/cdk` | Low-level helpers that Material is built on (and the test harnesses). |
| `angular-oauth2-oidc` | OAuth2/OIDC login against Keycloak with Authorization Code + PKCE. |
| `rxjs` | Streams (`Observable`) used by the HTTP client and the interceptors. |
| `tslib` | Shared helper functions that the TypeScript compiler emits, kept in one copy. |

## Development dependencies (build, lint and test only, never shipped)

| Package | What it is for |
|---|---|
| `@angular/cli` | The `ng` command. |
| `@angular/build` | The builder that bundles the app and runs the unit tests. |
| `@angular/compiler-cli` | Ahead-of-time compiler that checks templates at build time. |
| `typescript` | The TypeScript compiler. |
| `eslint`, `@eslint/js` | The linter and its base rules. |
| `angular-eslint`, `typescript-eslint` | Angular- and TypeScript-specific lint rules. |
| `prettier` | Code formatter. |
| `vitest` | The unit-test runner. |
| `jsdom` | A fake browser DOM so component tests run without a real browser. |
