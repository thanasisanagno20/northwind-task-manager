# The Keycloak realm file, explained setting by setting

`keycloak/northwind-realm.json` is imported by Keycloak on its first start (`start-dev --import-realm`). JSON cannot
contain comments, so this page explains every part of it. Open both files side by side.

A *realm* is Keycloak's word for one isolated set of users, roles and applications. Ours is called `northwind`.

## 1. Realm settings

| Setting | Value | What it means |
|---|---|---|
| `realm` | `northwind` | The name; it is part of every URL (`/realms/northwind/...`) and of the token issuer. |
| `displayName` | Northwind Studio | Shown on the login page. |
| `enabled` | `true` | The realm accepts logins. |
| `sslRequired` | `external` | HTTPS is required for clients that are not on `localhost`/private networks. The demo runs on `localhost`, so plain HTTP is accepted. |
| `registrationAllowed` | `false` | Nobody can create an account from the login page; users exist only because an administrator created them. |
| `resetPasswordAllowed` | `false` | No "forgot password" link (there is no mail server in the demo). |
| `rememberMe` | `false` | No "remember me" checkbox; the session ends with the idle timeout below. |
| `loginWithEmailAllowed` | `false` | Users sign in with their username only. |
| `duplicateEmailsAllowed` | `false` | Two accounts cannot share an e-mail address. |
| `bruteForceProtected` | `true` | Keycloak slows down password guessing (the next five settings tune it). |
| `failureFactor` | `10` | After 10 failed logins the account is temporarily locked. |
| `waitIncrementSeconds` | `60` | Each further lock adds 60 seconds of waiting. |
| `maxFailureWaitSeconds` | `900` | The wait never exceeds 15 minutes. |
| `maxDeltaTimeSeconds` | `43200` | Failures older than 12 hours are forgotten. |
| `permanentLockout` | `false` | Locks are temporary, so an attacker cannot lock a real user out forever. |
| `accessTokenLifespan` | `300` | An access token is valid for 5 minutes. A short life limits the damage of a stolen token. |
| `ssoSessionIdleTimeout` | `1800` | The login session ends after 30 minutes without activity. |
| `ssoSessionMaxLifespan` | `36000` | ... and after at most 10 hours in any case. |
| `revokeRefreshToken` | `true` | Every refresh token can be used only once; using it hands out a new one (refresh token rotation). |
| `refreshTokenMaxReuse` | `0` | No reuse at all: a second use of the same refresh token is rejected. |

## 2. Realm roles

Two roles carry the application's authorization (they appear in the token under `realm_access.roles`):

* `assigner` – the team lead: sees and manages all tasks.
* `assignee` – a team member: sees their own tasks and changes their status.

The backend turns them into `ROLE_ASSIGNER` / `ROLE_ASSIGNEE` (`KeycloakRealmRoleConverter`).

## 3. Clients (the applications that talk to Keycloak)

All three clients have `directAccessGrantsEnabled: false`: the password grant (sending a password directly to the
token endpoint) is switched off everywhere, as RFC 9700 recommends. `implicitFlowEnabled: false` switches off the old
implicit flow. `fullScopeAllowed: false` means a token only carries the roles that are explicitly mapped to the client
(see `scopeMappings` below), not every role the user has.

### `task-manager-frontend` (the Angular app)

* `publicClient: true` – a browser app cannot keep a secret, so it has none.
* `standardFlowEnabled: true` – it uses the Authorization Code flow.
* `pkce.code.challenge.method: S256` – PKCE is mandatory, with SHA-256. This is what protects the code in the browser.
* `redirectUris: ["http://localhost:4200/"]` – the exact address Keycloak may send the user back to. No wildcards.
* `post.logout.redirect.uris` – where Keycloak may send the user after logout.
* `webOrigins` – the origin allowed to call Keycloak from JavaScript (CORS).
* The mapper **"audience task-manager-backend"** adds `task-manager-backend` to the token's `aud` claim. The backend
  refuses tokens that do not contain it (a token minted for another application is useless against our API).
* `defaultClientScopes` – the standard bundles of claims put into the token (`roles` gives `realm_access`,
  `profile` gives the name and username).

### `task-manager-swagger` (Swagger UI)

The same settings as the frontend (public, PKCE), but with the redirect address of the Swagger UI page served by the
backend: `http://localhost:8081/swagger-ui/oauth2-redirect.html`. It exists so a reviewer can try the API in the
browser with a real login.

### `task-manager-backend` (the API itself)

* `publicClient: false` and `clientAuthenticatorType: client-secret` – a confidential client that proves who it is with
  a secret.
* `secret: "${KC_BACKEND_CLIENT_SECRET}"` – a **placeholder**. Keycloak replaces `${...}` with the environment variable
  of that name while importing. The variable is set by `docker/keycloak/entrypoint.sh` from a randomly generated file,
  so **no secret is stored in the repository**.
* `standardFlowEnabled: false`, `serviceAccountsEnabled: true` – nobody logs in through this client; it only uses its
  own "service account" (the client credentials grant) to call the Keycloak Admin API and list the assignees.
* `clientScopeMappings.realm-management → view-users` gives that service account exactly one right: to view users.
  It cannot change anything.

## 4. `scopeMappings`

For the frontend and Swagger clients the roles `assigner` and `assignee` are allowed into their tokens. Combined with
`fullScopeAllowed: false` this is a whitelist.

## 5. Users

Four demo users with fixed ids (so the application, the seed data and the tests can refer to them):

| Username | Id | Role |
|---|---|---|
| alice | `a11ce000-0000-4000-8000-000000000001` | assigner |
| bob | `b0b00000-0000-4000-8000-000000000002` | assignee |
| carol | `ca201000-0000-4000-8000-000000000003` | assignee |
| dave | `da7e0000-0000-4000-8000-000000000004` | assignee |

Each user's password is also a placeholder (`${ALICE_PASSWORD}`, `${BOB_PASSWORD}`, ...), filled from random files
generated on the first start. `temporary: false` means the user is not forced to change it at the first login. After
import Keycloak stores only a salted hash. The values can be shown with `docker compose logs secrets-init`.

## 6. What to remember

* No password or secret is in the file; everything secret is a `${...}` placeholder.
* The application never sees user passwords: it only validates tokens.
* The password grant is off, so automated tests must log in through the real browser flow (PKCE), as users do.
