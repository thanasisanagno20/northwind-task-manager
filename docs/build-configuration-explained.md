# Build and configuration files, explained

Several configuration files are JSON, which cannot contain comments. This page explains the ones you will meet.
(The Keycloak realm has its own page: [keycloak-realm-explained.md](keycloak-realm-explained.md).)

## `frontend/package.json`

* `scripts` – shortcuts run with `npm run <name>`: `start` (dev server), `build` (production build), `test` (unit
  tests with Vitest), `lint` (ESLint).
* `dependencies` – libraries shipped to the browser: Angular itself (`@angular/*`), Angular Material and CDK (UI
  components), `angular-oauth2-oidc` (the OpenID Connect client), `rxjs` (streams, used by HTTP) and `tslib`.
* `devDependencies` – tools used only while developing: the Angular build tools, ESLint with the Angular and
  TypeScript rules, Prettier (formatting), jsdom (a fake browser for tests), Vitest (test runner), TypeScript.
* `angular-oauth2-oidc` is pinned to an exact version (no `^`) because the authentication code depends on its details.
* `package-lock.json` records the exact version of every installed library, so `npm ci` (used in Docker) always
  installs the same thing.

## `frontend/angular.json`

* `projects.frontend` – the one application. `prefix: "app"` means component selectors start with `app-`;
  new components default to SCSS styles.
* `architect.build` – how to build: entry file `src/main.ts`, global styles `src/styles.scss`, static files from
  `public/`.
  * `production` configuration (the default for builds): size **budgets** (warning above 700 kB, error above 1 MB of
    initial download; a single component's styles must stay below 4 kB/8 kB), minification, and `outputHashing: all`,
    which puts a content hash in every file name so browsers can cache bundles for a year (see `nginx/default.conf`).
  * `inlineCritical: false` – keeps stylesheets as separate files; inlining critical CSS would add an inline style that
    the Content-Security-Policy forbids.
  * `development` configuration: no optimisation and source maps, for debugging.
* `architect.serve` – the dev server on port 4200. `proxyConfig` points to `proxy.conf.json`.
* `architect.test` – unit tests (Vitest builder). `architect.lint` – which files ESLint checks.

## `frontend/proxy.conf.json`

Used only by `ng serve`. It forwards every request starting with `/api` to the backend on `localhost:8081`, so during
development the browser also talks to a single origin, exactly like with nginx in Docker.

## `frontend/tsconfig*.json`

`tsconfig.json` holds the shared TypeScript settings (see the comments inside it); `tsconfig.app.json` is for
application code, `tsconfig.spec.json` for tests. These three files accept comments and are commented.

## `backend/pom.xml`

Maven's project file; it is commented inline. In short: Spring Boot 3.5 parent, Java 21, the starters for web,
validation, JPA, security, OAuth2 resource server and actuator, springdoc for Swagger, Flyway and the PostgreSQL
driver, and test libraries (JUnit, Mockito, Spring Security test, Testcontainers).

## `backend/src/main/resources/application.yml`

Commented inline: every setting has an explanation. Values that differ per environment come from environment
variables set in `docker-compose.yml`; secrets come from files (`spring.config.import=configtree:`).

## Docker files

`docker-compose.yml`, `docker-compose.dev.yml`, both `Dockerfile`s, `frontend/nginx/default.conf` and the shell
scripts under `docker/` are commented line by line.
