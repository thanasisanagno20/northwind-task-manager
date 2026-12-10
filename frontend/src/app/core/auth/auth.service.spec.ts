// Angular test helpers (TestBed and friends): TestBed.
import { TestBed } from '@angular/core/testing';
// The OIDC library whose OAuthService we replace with a fake in these tests.
import { OAuthEvent, OAuthService } from 'angular-oauth2-oidc';
// RxJS streams (Observables): Subject.
import { Subject } from 'rxjs';
// Our own code from ../api/models: CurrentUser.
import { CurrentUser } from '../api/models';
// Our own code from ../api/user-api: UserApi.
import { UserApi } from '../api/user-api';
// Our own code from ./auth.service: AuthService, roleFromClaims.
import { AuthService, roleFromClaims } from './auth.service';

/** Builds an unsigned JWT with the given payload (the client never verifies signatures). */
function fakeJwt(payload: object): string {
  // Same base64url encoding a real token uses; the signature part is just "sig".
  const json = new TextEncoder().encode(JSON.stringify(payload));
  const base64 = btoa(String.fromCharCode(...json));
  return `e30.${base64.replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')}.sig`;
}

describe('AuthService', () => {
  // A hand-made stand-in for OAuthService: every method is a spy whose result a test can choose.
  let oauth: {
    events: Subject<OAuthEvent>;
    configure: ReturnType<typeof vi.fn>;
    loadDiscoveryDocument: ReturnType<typeof vi.fn>;
    tryLoginCodeFlow: ReturnType<typeof vi.fn>;
    setupAutomaticSilentRefresh: ReturnType<typeof vi.fn>;
    hasValidAccessToken: ReturnType<typeof vi.fn>;
    getAccessToken: ReturnType<typeof vi.fn>;
    getIdentityClaims: ReturnType<typeof vi.fn>;
    getRefreshToken: ReturnType<typeof vi.fn>;
    refreshToken: ReturnType<typeof vi.fn>;
    initCodeFlow: ReturnType<typeof vi.fn>;
    logOut: ReturnType<typeof vi.fn>;
  };
  // The real AuthService under test, and a Subject that lets a test decide when /api/me answers.
  let service: AuthService;
  let me: Subject<CurrentUser>;

  beforeEach(() => {
    oauth = {
      // Subject: a stream the test can push library events into.
      events: new Subject<OAuthEvent>(),
      configure: vi.fn(),
      // Defaults: discovery and login callback succeed, nobody is signed in.
      loadDiscoveryDocument: vi.fn().mockResolvedValue({}),
      tryLoginCodeFlow: vi.fn().mockResolvedValue(undefined),
      setupAutomaticSilentRefresh: vi.fn(),
      hasValidAccessToken: vi.fn().mockReturnValue(false),
      getAccessToken: vi.fn().mockReturnValue(null),
      getIdentityClaims: vi.fn().mockReturnValue(null),
      getRefreshToken: vi.fn().mockReturnValue(null),
      refreshToken: vi.fn(),
      initCodeFlow: vi.fn(),
      logOut: vi.fn(),
    };
    me = new Subject<CurrentUser>();
    TestBed.configureTestingModule({
      providers: [
        // Inject the fakes instead of the real library and the real API client.
        { provide: OAuthService, useValue: oauth },
        { provide: UserApi, useValue: { me: () => me } },
      ],
    });
    service = TestBed.inject(AuthService);
  });

  // Simulates a signed-in user: a valid token with these roles, these identity claims, and a library event.
  function signInAs(roles: string[], claims: object): void {
    oauth.hasValidAccessToken.mockReturnValue(true);
    oauth.getAccessToken.mockReturnValue(fakeJwt({ realm_access: { roles } }));
    oauth.getIdentityClaims.mockReturnValue(claims);
    oauth.events.next({ type: 'token_received' } as OAuthEvent);
  }

  it('prefers the role from /api/me over the token claims once loaded', () => {
    // The token hint says assignee...
    signInAs(['assignee'], { name: 'Alice Anderson', preferred_username: 'alice' });
    expect(service.role()).toBe('ASSIGNEE');

    // ...but the authoritative /api/me answer says assigner, and it wins.
    service.loadCurrentUser();
    me.next({ id: 'u1', username: 'alice', fullName: 'Alice A.', role: 'ASSIGNER' });

    expect(service.user()).toEqual({ username: 'alice', fullName: 'Alice A.', role: 'ASSIGNER' });
    expect(service.isAssigner()).toBe(true);
  });

  it('keeps the token claims when /api/me fails', () => {
    signInAs(['assignee'], { name: 'Bob Brown', preferred_username: 'bob' });

    service.loadCurrentUser();
    // /api/me fails: the app keeps working with what the token says.
    me.error(new Error('500'));

    expect(service.user()?.fullName).toBe('Bob Brown');
  });

  it('configures code flow with PKCE, exact redirect URIs and refresh-token renewal', async () => {
    await service.init();

    // The first argument of the first configure() call is the OIDC settings object.
    const config = oauth.configure.mock.calls[0][0];
    expect(config).toMatchObject({
      issuer: 'http://localhost:8080/realms/northwind',
      clientId: 'task-manager-frontend',
      responseType: 'code',
      scope: 'openid profile',
      redirectUri: `${location.origin}/`,
      postLogoutRedirectUri: `${location.origin}/`,
      requireHttps: 'remoteOnly',
      useSilentRefresh: false,
    });
    // PKCE must stay on (disablePKCE not set).
    expect(config.disablePKCE).toBeFalsy();
    expect(oauth.tryLoginCodeFlow).toHaveBeenCalled();
    expect(oauth.setupAutomaticSilentRefresh).toHaveBeenCalled();
    expect(service.status()).toBe('ready');
  });

  it('reports unavailable when the discovery document cannot be loaded', async () => {
    // Keycloak cannot be reached.
    oauth.loadDiscoveryDocument.mockRejectedValue(new Error('network'));

    await service.init();

    // The app says so instead of looping on redirects, and does not even try the login callback.
    expect(service.status()).toBe('unavailable');
    expect(oauth.tryLoginCodeFlow).not.toHaveBeenCalled();
  });

  it('removes the iss and session_state callback parameters from the address bar', async () => {
    // Remember the address, pretend we came back from Keycloak with extra parameters, and restore it afterwards.
    const original = location.pathname + location.search + location.hash;
    history.replaceState(
      null,
      '',
      '/tasks?iss=http%3A%2F%2Fkc%2Frealms%2Fx&session_state=abc&status=TODO',
    );
    try {
      await service.init();

      // Only our own parameter (status) remains in the address bar.
      expect(location.pathname).toBe('/tasks');
      expect(location.search).toBe('?status=TODO');
    } finally {
      history.replaceState(null, '', original);
    }
  });

  it('still becomes ready when the login callback is invalid', async () => {
    // A stale or forged callback must not crash the app; the guard will start a new login.
    oauth.tryLoginCodeFlow.mockRejectedValue(new Error('invalid state'));

    await service.init();

    expect(service.status()).toBe('ready');
  });

  it('derives user and role from the tokens', () => {
    oauth.hasValidAccessToken.mockReturnValue(true);
    oauth.getAccessToken.mockReturnValue(fakeJwt({ realm_access: { roles: ['assigner'] } }));
    // Greek letters check that non-ASCII names survive.
    oauth.getIdentityClaims.mockReturnValue({
      name: 'Αλίκη Anderson',
      preferred_username: 'alice',
    });
    oauth.events.next({ type: 'token_received' } as OAuthEvent);

    expect(service.user()).toEqual({
      username: 'alice',
      fullName: 'Αλίκη Anderson',
      role: 'ASSIGNER',
    });
    expect(service.isAssigner()).toBe(true);
  });

  it('has no user when signed out', () => {
    // Nobody signed in: no user, no role, and certainly not an assigner.
    expect(service.user()).toBeNull();
    expect(service.role()).toBeNull();
    expect(service.isAssigner()).toBe(false);
  });

  it('renews an expired access token with the refresh token', async () => {
    // The access token expired but a refresh token exists; a successful refresh makes the token valid.
    oauth.getRefreshToken.mockReturnValue('refresh');
    oauth.refreshToken.mockImplementation(async () => {
      oauth.hasValidAccessToken.mockReturnValue(true);
      return {};
    });

    expect(await service.ensureAuthenticated()).toBe(true);
  });

  it('is not authenticated when refreshing fails', async () => {
    oauth.getRefreshToken.mockReturnValue('refresh');
    // Keycloak rejects the refresh token (for example the session ended).
    oauth.refreshToken.mockRejectedValue(new Error('invalid_grant'));

    expect(await service.ensureAuthenticated()).toBe(false);
  });

  it('only exposes the access token while it is valid', () => {
    // An expired token must never be handed out.
    oauth.getAccessToken.mockReturnValue('token');
    expect(service.accessToken()).toBeNull();
    oauth.hasValidAccessToken.mockReturnValue(true);
    expect(service.accessToken()).toBe('token');
  });

  it('shares one refresh request between concurrent callers', async () => {
    oauth.getRefreshToken.mockReturnValue('refresh');
    // The fake refresh stays pending until the test calls finish().
    let finish: () => void = () => undefined;
    oauth.refreshToken.mockImplementation(
      () =>
        new Promise<void>((resolve) => {
          finish = () => {
            oauth.hasValidAccessToken.mockReturnValue(true);
            oauth.getAccessToken.mockReturnValue('fresh');
            resolve();
          };
        }),
    );

    // Two callers ask at the same time...
    const first = service.validAccessToken();
    const second = service.refreshAccessToken();
    await Promise.resolve();
    finish();

    expect(await first).toBe('fresh');
    expect(await second).toBe(true);
    // ...but only one request goes to Keycloak (refresh tokens may be single-use).
    expect(oauth.refreshToken).toHaveBeenCalledOnce();
  });

  it('starts the login redirect only once', () => {
    // Calling login twice (two failing requests) must not start two redirects.
    service.login();
    service.login();
    expect(oauth.initCodeFlow).toHaveBeenCalledOnce();
  });

  it('delegates login and logout to the OIDC library', () => {
    service.login();
    service.logout();
    expect(oauth.initCodeFlow).toHaveBeenCalled();
    expect(oauth.logOut).toHaveBeenCalled();
  });
});

// The pure function that turns Keycloak role names into the app's role.
describe('roleFromClaims', () => {
  it('maps realm roles to the application role', () => {
    expect(roleFromClaims({ realm_access: { roles: ['assignee'] } })).toBe('ASSIGNEE');
    expect(roleFromClaims({ realm_access: { roles: ['offline_access', 'assigner'] } })).toBe(
      'ASSIGNER',
    );
    // Unknown roles and missing claims give no application role.
    expect(roleFromClaims({ realm_access: { roles: ['other'] } })).toBeNull();
    expect(roleFromClaims({})).toBeNull();
  });
});
