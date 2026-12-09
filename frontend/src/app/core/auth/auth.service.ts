import { DestroyRef, DOCUMENT, Injectable, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { OAuthService } from 'angular-oauth2-oidc';
import { environment } from '../../../environments/environment';
import { CurrentUser } from '../api/models';
import { UserApi } from '../api/user-api';
import { buildAuthConfig } from './auth.config';
import { AuthStatus, Role, SessionUser } from './auth.models';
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
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly oauth = inject(OAuthService);
  private readonly document = inject(DOCUMENT);
  private readonly userApi = inject(UserApi);

  /** Bumped whenever the library stores, refreshes or removes tokens, so computeds re-read them. */
  private readonly tokenRevision = signal(0);
  private readonly statusState = signal<AuthStatus>('initializing');
  private refreshInFlight: Promise<boolean> | null = null;
  private loginStarted = false;

  readonly status = this.statusState.asReadonly();

  /** User derived from the current tokens, or `null` when signed out. */
  private readonly tokenUser = computed<SessionUser | null>(() => {
    this.tokenRevision();
    if (!this.oauth.hasValidAccessToken()) {
      return null;
    }
    const idClaims = (this.oauth.getIdentityClaims() ?? {}) as Record<string, unknown>;
    const accessClaims = decodeJwtPayload(this.oauth.getAccessToken()) ?? {};
    const username =
      stringClaim(idClaims, 'preferred_username') ??
      stringClaim(accessClaims, 'preferred_username') ??
      '';
    return {
      username,
      fullName: stringClaim(idClaims, 'name') ?? stringClaim(accessClaims, 'name') ?? username,
      role: roleFromClaims(accessClaims),
    };
  });

  /** `GET /api/me` result once loaded; authoritative over the token claims. */
  private readonly currentUser = signal<CurrentUser | null>(null);

  /** Signed-in user: `/api/me` when loaded, token claims while it loads; `null` when signed out. */
  readonly user = computed<SessionUser | null>(() => {
    const fromToken = this.tokenUser();
    if (!fromToken) {
      return null;
    }
    const me = this.currentUser();
    return me ? { username: me.username, fullName: me.fullName, role: me.role } : fromToken;
  });
  readonly role = computed<Role | null>(() => this.user()?.role ?? null);
  readonly isAssigner = computed(() => this.role() === 'ASSIGNER');

  constructor() {
    this.oauth.events
      .pipe(takeUntilDestroyed(inject(DestroyRef)))
      .subscribe(() => this.tokenRevision.update((n) => n + 1));
  }

  /**
   * Loads the caller from `GET /api/me`. The backend's view of the role wins over the token hint;
   * on failure the token claims stay in use (errors are reported by the global error handling).
   */
  loadCurrentUser(): void {
    this.userApi.me().subscribe({
      next: (me) => this.currentUser.set(me),
      error: () => undefined,
    });
  }

  /**
   * Runs once at start-up (app initializer): loads the discovery document, completes a pending
   * login if the URL carries `code`/`state`, and schedules refresh-token renewal.
   * Never rejects, so the app can still render a message when Keycloak is down.
   */
  async init(): Promise<void> {
    this.oauth.configure(buildAuthConfig(environment.auth, this.document.location.origin));
    try {
      await this.oauth.loadDiscoveryDocument();
    } catch {
      this.statusState.set('unavailable');
      return;
    }
    try {
      await this.oauth.tryLoginCodeFlow();
    } catch {
      // Invalid or replayed callback (e.g. stale `state`): ignore it; the guard starts a fresh login.
    }
    this.removeCallbackParams();
    this.oauth.setupAutomaticSilentRefresh();
    this.tokenRevision.update((n) => n + 1);
    this.statusState.set('ready');
  }

  /**
   * The library strips `code` and `state` from the callback URL, but Keycloak also sends `iss`
   * (RFC 9207) and `session_state`. Remove them too, so they don't stay in the address bar and
   * end up in bookmarks or shared links.
   */
  private removeCallbackParams(): void {
    const url = new URL(this.document.location.href);
    const params = ['iss', 'session_state'].filter((name) => url.searchParams.has(name));
    if (params.length === 0) {
      return;
    }
    params.forEach((name) => url.searchParams.delete(name));
    this.document.defaultView?.history.replaceState(
      this.document.defaultView.history.state,
      '',
      url.pathname + url.search + url.hash,
    );
  }

  hasValidAccessToken(): boolean {
    return this.oauth.hasValidAccessToken();
  }

  /**
   * Resolves `true` if the user has a usable access token, renewing an expired one with the
   * refresh token first (e.g. after the tab slept), so a reload does not force a new login.
   */
  async ensureAuthenticated(): Promise<boolean> {
    return this.oauth.hasValidAccessToken() || this.refreshAccessToken();
  }

  /**
   * Access token for an API call. An expired token is renewed with the refresh token first, so
   * requests made right after the computer wakes up do not go out without a token.
   */
  async validAccessToken(): Promise<string | null> {
    if (!this.oauth.hasValidAccessToken()) {
      await this.refreshAccessToken();
    }
    return this.accessToken();
  }

  /**
   * Renews the access token with the refresh token. Concurrent callers share one refresh
   * request, because Keycloak may rotate refresh tokens and a second parallel refresh would fail.
   *
   * @returns whether a valid access token is available afterwards
   */
  refreshAccessToken(): Promise<boolean> {
    if (!this.refreshInFlight) {
      this.refreshInFlight = this.doRefresh().finally(() => (this.refreshInFlight = null));
    }
    return this.refreshInFlight;
  }

  /**
   * Redirects the browser to the Keycloak login page (Authorization Code + PKCE). Runs at most
   * once per page load, so several requests failing together cause a single redirect.
   */
  login(): void {
    if (this.loginStarted) {
      return;
    }
    this.loginStarted = true;
    this.oauth.initCodeFlow();
  }

  /** Clears local tokens and ends the Keycloak session (end-session with `id_token_hint`). */
  logout(): void {
    this.oauth.logOut();
  }

  /** Current access token for the `/api` interceptor, or `null`. */
  accessToken(): string | null {
    return this.oauth.hasValidAccessToken() ? this.oauth.getAccessToken() : null;
  }

  private async doRefresh(): Promise<boolean> {
    if (!this.oauth.getRefreshToken()) {
      return false;
    }
    try {
      await this.oauth.refreshToken();
      return this.oauth.hasValidAccessToken();
    } catch {
      return false;
    }
  }
}

function stringClaim(claims: Record<string, unknown>, name: string): string | null {
  const value = claims[name];
  return typeof value === 'string' && value.length > 0 ? value : null;
}

/** Maps Keycloak realm roles (`realm_access.roles`) to the application role. */
export function roleFromClaims(claims: Record<string, unknown>): Role | null {
  const realmAccess = claims['realm_access'] as { roles?: unknown } | undefined;
  const roles = Array.isArray(realmAccess?.roles) ? realmAccess.roles : [];
  if (roles.includes('assigner')) {
    return 'ASSIGNER';
  }
  if (roles.includes('assignee')) {
    return 'ASSIGNEE';
  }
  return null;
}
