// Angular building blocks: signal = reactive value, computed = value derived from signals, inject = get a service.
import { DestroyRef, DOCUMENT, Injectable, computed, inject, signal } from '@angular/core';
// Automatically unsubscribes from a stream when the owner is destroyed (prevents memory leaks).
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
// The OIDC library's main service (login redirect, token storage and renewal).
import { OAuthService } from 'angular-oauth2-oidc';
// Our own code from ../../../environments/environment: environment.
import { environment } from '../../../environments/environment';
// Our own code from ../api/models: CurrentUser.
import { CurrentUser } from '../api/models';
// Our own code from ../api/user-api: UserApi.
import { UserApi } from '../api/user-api';
// Our own code from ./auth.config: buildAuthConfig.
import { buildAuthConfig } from './auth.config';
// Our own code from ./auth.models: AuthStatus, Role, SessionUser.
import { AuthStatus, Role, SessionUser } from './auth.models';
// Our own code from ./jwt: decodeJwtPayload.
import { decodeJwtPayload } from './jwt';

/**
 * Single entry point for authentication state, wrapping `angular-oauth2-oidc`.
 *
 * Why a wrapper: components and guards depend on a small signal-based API (`user`, `role`,
 * `isAssigner`) instead of the library, so the library could be swapped (see ADR-015) and tests
 * can replace this service with a plain stub.
 *
 * Role and name are read from the tokens only as UI hints; the backend decides what the caller
 * may do on every request.
 */
// One shared instance for the whole application.
@Injectable({ providedIn: 'root' })
// Declares the class AuthService.
export class AuthService {
  // The library service doing the OIDC work.
  private readonly oauth = inject(OAuthService);
  // The page's document (injected so tests can fake it).
  private readonly document = inject(DOCUMENT);
  // HTTP calls to /api/me.
  private readonly userApi = inject(UserApi);

  /** Bumped whenever the library stores, refreshes or removes tokens, so computeds re-read them. */
  private readonly tokenRevision = signal(0);
  // Writable internal state...
  private readonly statusState = signal<AuthStatus>('initializing');
  // The refresh request currently running, if any, so parallel callers can share it.
  private refreshInFlight: Promise<boolean> | null = null;
  // Becomes true after the first redirect to Keycloak so we redirect only once.
  private loginStarted = false;

  // ...and a read-only view of it for everyone else.
  readonly status = this.statusState.asReadonly();

  /** User derived from the current tokens, or `null` when signed out. */
  private readonly tokenUser = computed<SessionUser | null>(() => {
    // Reading the signal makes this computed value re-run whenever the tokens change.
    this.tokenRevision();
    // Signed out (no valid access token): there is no user.
    if (!this.oauth.hasValidAccessToken()) {
      // Gives back null.
      return null;
    }
    // Claims from the ID token (who the user is) and from the access token (what they may do).
    const idClaims = (this.oauth.getIdentityClaims() ?? {}) as Record<string, unknown>;
    // Local value accessClaims: decodeJwtPayload(this.oauth.getAccessToken()) ?? {}
    const accessClaims = decodeJwtPayload(this.oauth.getAccessToken()) ?? {};
    // Prefer the ID token's value, fall back to the access token, and finally to an empty string.
    const username =
      stringClaim(idClaims, 'preferred_username') ??
      stringClaim(accessClaims, 'preferred_username') ??
      '';
    // Gives back {.
    return {
      // Item: username.
      username,
      fullName: stringClaim(idClaims, 'name') ?? stringClaim(accessClaims, 'name') ?? username,
      role: roleFromClaims(accessClaims),
    };
  });

  /** `GET /api/me` result once loaded; authoritative over the token claims. */
  private readonly currentUser = signal<CurrentUser | null>(null);

  /** Signed-in user: `/api/me` when loaded, token claims while it loads; `null` when signed out. */
  readonly user = computed<SessionUser | null>(() => {
    // Local value fromToken: this.tokenUser()
    const fromToken = this.tokenUser();
    // Signed out.
    if (!fromToken) {
      // Gives back null.
      return null;
    }
    // The server's answer wins over the token, once it has arrived.
    const me = this.currentUser();
    // Gives back me ? { username: me.username, fullName: me.fullName, r....
    return me ? { username: me.username, fullName: me.fullName, role: me.role } : fromToken;
  });
  // Shortcuts used by templates and guards.
  readonly role = computed<Role | null>(() => this.user()?.role ?? null);
  // Property isAssigner: computed(() => this.role() === 'ASSIGNER').
  readonly isAssigner = computed(() => this.role() === 'ASSIGNER');

  // Call constructor.
  constructor() {
    // The library emits an event whenever tokens are received, renewed or removed; bump the counter so every
    // computed value above recalculates.
    this.oauth.events
      .pipe(takeUntilDestroyed(inject(DestroyRef)))
      // Start listening to the stream.
      .subscribe(() => this.tokenRevision.update((n) => n + 1));
  }

  /**
   * Loads the caller from `GET /api/me`. The backend's view of the role wins over the token hint;
   * on failure the token claims stay in use (errors are reported by the global error handling).
   */
  loadCurrentUser(): void {
    // Call me on this.userApi.
    this.userApi.me().subscribe({
      // Store the answer; the computed user() then switches from the token hint to this value.
      next: (me) => this.currentUser.set(me),
      // Keep using the token hint on failure; the error interceptor already informed the user.
      error: () => undefined,
    });
  }

  /**
   * Runs once at start-up (app initializer): loads the discovery document, completes a pending
   * login if the URL carries `code`/`state`, and schedules refresh-token renewal.
   * Never rejects, so the app can still render a message when Keycloak is down.
   */
  async init(): Promise<void> {
    // Give the library its settings, using the current page's origin for the redirect URIs.
    this.oauth.configure(buildAuthConfig(environment.auth, this.document.location.origin));
    // Start of a block where an error is handled.
    try {
      // Download Keycloak's OIDC metadata (endpoints and signing keys location).
      await this.oauth.loadDiscoveryDocument();
      // Handle the error here.
    } catch {
      // Keycloak unreachable: tell the UI to show "Sign-in is unavailable" and stop here.
      this.statusState.set('unavailable');
      // Stop here; nothing more to do.
      return;
    }
    // Start of a block where an error is handled.
    try {
      // If the URL contains ?code=...&state=..., exchange the code for tokens (the second half of the login).
      await this.oauth.tryLoginCodeFlow();
      // Handle the error here.
    } catch {
      // Invalid or replayed callback (e.g. stale `state`): ignore it; the guard starts a fresh login.
    }
    // Tidy the address bar.
    this.removeCallbackParams();
    // Renew the access token automatically shortly before it expires (using the refresh token).
    this.oauth.setupAutomaticSilentRefresh();
    // Make dependent computed values re-read the freshly stored tokens.
    this.tokenRevision.update((n) => n + 1);
    // Update the signal statusState to 'ready'.
    this.statusState.set('ready');
  }

  /**
   * The library strips `code` and `state` from the callback URL, but Keycloak also sends `iss`
   * (RFC 9207) and `session_state`. Remove them too, so they don't stay in the address bar and
   * end up in bookmarks or shared links.
   */
  private removeCallbackParams(): void {
    // Local value url: new URL(this.document.location.href)
    const url = new URL(this.document.location.href);
    // Which of the two unwanted parameters are actually present.
    const params = ['iss', 'session_state'].filter((name) => url.searchParams.has(name));
    // Nothing to remove.
    if (params.length === 0) {
      // Stop here; nothing more to do.
      return;
    }
    // Call forEach on params.
    params.forEach((name) => url.searchParams.delete(name));
    // replaceState rewrites the address bar without reloading the page or adding a history entry.
    this.document.defaultView?.history.replaceState(
      this.document.defaultView.history.state,
      '',
      url.pathname + url.search + url.hash,
    );
  }

  // True while the stored access token exists and has not expired.
  hasValidAccessToken(): boolean {
    // Gives back this.oauth.hasValidAccessToken().
    return this.oauth.hasValidAccessToken();
  }

  /**
   * Resolves `true` if the user has a usable access token, renewing an expired one with the
   * refresh token first (e.g. after the tab slept), so a reload does not force a new login.
   */
  async ensureAuthenticated(): Promise<boolean> {
    // Short-circuit: only try to renew when the current token is not valid.
    return this.oauth.hasValidAccessToken() || this.refreshAccessToken();
  }

  /**
   * Access token for an API call. An expired token is renewed with the refresh token first, so
   * requests made right after the computer wakes up do not go out without a token.
   */
  async validAccessToken(): Promise<string | null> {
    // Renew first if needed; whether it worked or not, return whatever valid token exists (or null).
    if (!this.oauth.hasValidAccessToken()) {
      // Call refreshAccessToken on this.
      await this.refreshAccessToken();
    }
    // Gives back this.accessToken().
    return this.accessToken();
  }

  /**
   * Renews the access token with the refresh token. Concurrent callers share one refresh
   * request, because Keycloak may rotate refresh tokens and a second parallel refresh would fail.
   *
   * @returns whether a valid access token is available afterwards
   */
  refreshAccessToken(): Promise<boolean> {
    // Start a refresh only if none is running; everybody awaits the same promise.
    if (!this.refreshInFlight) {
      // finally(): clear the marker when done, successful or not, so a later refresh can start.
      this.refreshInFlight = this.doRefresh().finally(() => (this.refreshInFlight = null));
    }
    // Gives back this.refreshInFlight.
    return this.refreshInFlight;
  }

  /**
   * Redirects the browser to the Keycloak login page (Authorization Code + PKCE). Runs at most
   * once per page load, so several requests failing together cause a single redirect.
   */
  login(): void {
    // Already redirecting: ignore further calls.
    if (this.loginStarted) {
      // Stop here; nothing more to do.
      return;
    }
    // Store true in loginStarted.
    this.loginStarted = true;
    // Builds the Keycloak URL with a PKCE challenge and state, and sends the browser there.
    this.oauth.initCodeFlow();
  }

  /** Clears local tokens and ends the Keycloak session (end-session with `id_token_hint`). */
  logout(): void {
    // Removes the tokens and redirects to Keycloak's logout endpoint, which ends the single sign-on session.
    this.oauth.logOut();
  }

  /** Current access token for the `/api` interceptor, or `null`. */
  accessToken(): string | null {
    // Never hand out an expired token.
    return this.oauth.hasValidAccessToken() ? this.oauth.getAccessToken() : null;
  }

  // Method: do refresh.
  private async doRefresh(): Promise<boolean> {
    // Without a refresh token there is nothing to renew with.
    if (!this.oauth.getRefreshToken()) {
      // Gives back false.
      return false;
    }
    // Start of a block where an error is handled.
    try {
      // Asks Keycloak for a new access token (and, with rotation, a new refresh token).
      await this.oauth.refreshToken();
      // Gives back this.oauth.hasValidAccessToken().
      return this.oauth.hasValidAccessToken();
      // Handle the error here.
    } catch {
      // Refresh token expired or revoked: the session cannot be renewed.
      return false;
    }
  }
}

// Returns a claim only if it is a non-empty string; otherwise null (claims are untyped JSON).
function stringClaim(claims: Record<string, unknown>, name: string): string | null {
  // Local value value: claims[name]
  const value = claims[name];
  // Gives back typeof value === 'string' && value.length > 0 ? value ....
  return typeof value === 'string' && value.length > 0 ? value : null;
}

/** Maps Keycloak realm roles (`realm_access.roles`) to the application role. */
export function roleFromClaims(claims: Record<string, unknown>): Role | null {
  // Keycloak nests realm roles as { realm_access: { roles: [...] } }.
  const realmAccess = claims['realm_access'] as { roles?: unknown } | undefined;
  // Local value roles: Array.isArray(realmAccess?.roles) ? realmAccess.roles : []
  const roles = Array.isArray(realmAccess?.roles) ? realmAccess.roles : [];
  // Assigner wins when a user has both roles (same rule as the backend).
  if (roles.includes('assigner')) {
    // Gives back 'ASSIGNER'.
    return 'ASSIGNER';
  }
  // Condition: roles.includes('assignee').
  if (roles.includes('assignee')) {
    // Gives back 'ASSIGNEE'.
    return 'ASSIGNEE';
  }
  // Gives back null.
  return null;
}
