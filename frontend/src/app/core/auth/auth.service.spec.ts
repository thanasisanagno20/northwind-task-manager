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
  // Local value base64: btoa(String.fromCharCode(...json))
  const base64 = btoa(String.fromCharCode(...json));
  // Gives back `e30.${base64.replace(/\+/g, '-').replace(/\//g, '_').....
  return `e30.${base64.replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')}.sig`;
}

// Test group: AuthService.
describe('AuthService', () => {
  // A hand-made stand-in for OAuthService: every method is a spy whose result a test can choose.
  let oauth: {
    // Field events of type Subject<OAuthEvent>.
    events: Subject<OAuthEvent>;
    // Field configure of type ReturnType<typeof vi.fn>.
    configure: ReturnType<typeof vi.fn>;
    // Field loadDiscoveryDocument of type ReturnType<typeof vi.fn>.
    loadDiscoveryDocument: ReturnType<typeof vi.fn>;
    // Field tryLoginCodeFlow of type ReturnType<typeof vi.fn>.
    tryLoginCodeFlow: ReturnType<typeof vi.fn>;
    // Field setupAutomaticSilentRefresh of type ReturnType<typeof vi.fn>.
    setupAutomaticSilentRefresh: ReturnType<typeof vi.fn>;
    // Field hasValidAccessToken of type ReturnType<typeof vi.fn>.
    hasValidAccessToken: ReturnType<typeof vi.fn>;
    // Field getAccessToken of type ReturnType<typeof vi.fn>.
    getAccessToken: ReturnType<typeof vi.fn>;
    // Field getIdentityClaims of type ReturnType<typeof vi.fn>.
    getIdentityClaims: ReturnType<typeof vi.fn>;
    // Field getRefreshToken of type ReturnType<typeof vi.fn>.
    getRefreshToken: ReturnType<typeof vi.fn>;
    // Field refreshToken of type ReturnType<typeof vi.fn>.
    refreshToken: ReturnType<typeof vi.fn>;
    // Field initCodeFlow of type ReturnType<typeof vi.fn>.
    initCodeFlow: ReturnType<typeof vi.fn>;
    // Field logOut of type ReturnType<typeof vi.fn>.
    logOut: ReturnType<typeof vi.fn>;
  };
  // The real AuthService under test, and a Subject that lets a test decide when /api/me answers.
  let service: AuthService;
  // Variable me (Subject<CurrentUser>), filled in before each test.
  let me: Subject<CurrentUser>;

  // Runs before every test in this group.
  beforeEach(() => {
    // Set oauth to { ...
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
    // Call configureTestingModule on TestBed.
    TestBed.configureTestingModule({
      // Services this test or component provides.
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
    // Call mockReturnValue on oauth.hasValidAccessToken.
    oauth.hasValidAccessToken.mockReturnValue(true);
    // Call mockReturnValue on oauth.getAccessToken.
    oauth.getAccessToken.mockReturnValue(fakeJwt({ realm_access: { roles } }));
    // Call mockReturnValue on oauth.getIdentityClaims.
    oauth.getIdentityClaims.mockReturnValue(claims);
    // Call next on oauth.events.
    oauth.events.next({ type: 'token_received' } as OAuthEvent);
  }

  // Test: prefers the role from /api/me over the token claims once loaded.
  it('prefers the role from /api/me over the token claims once loaded', () => {
    // The token hint says assignee...
    signInAs(['assignee'], { name: 'Alice Anderson', preferred_username: 'alice' });
    // Checks that service.role() is 'ASSIGNEE'.
    expect(service.role()).toBe('ASSIGNEE');

    // ...but the authoritative /api/me answer says assigner, and it wins.
    service.loadCurrentUser();
    // Call next on me.
    me.next({ id: 'u1', username: 'alice', fullName: 'Alice A.', role: 'ASSIGNER' });

    // Checks that service.user() equals { username: 'alice', fullName: 'Alice A....
    expect(service.user()).toEqual({ username: 'alice', fullName: 'Alice A.', role: 'ASSIGNER' });
    // Checks that service.isAssigner() is true.
    expect(service.isAssigner()).toBe(true);
  });

  // Test: keeps the token claims when /api/me fails.
  it('keeps the token claims when /api/me fails', () => {
    // Call sign in as.
    signInAs(['assignee'], { name: 'Bob Brown', preferred_username: 'bob' });

    // Call loadCurrentUser on service.
    service.loadCurrentUser();
    // /api/me fails: the app keeps working with what the token says.
    me.error(new Error('500'));

    // Checks that service.user()?.fullName is 'Bob Brown'.
    expect(service.user()?.fullName).toBe('Bob Brown');
  });

  // Test: configures code flow with PKCE, exact redirect URIs and refresh-token renewal.
  it('configures code flow with PKCE, exact redirect URIs and refresh-token renewal', async () => {
    // Call init on service.
    await service.init();

    // The first argument of the first configure() call is the OIDC settings object.
    const config = oauth.configure.mock.calls[0][0];
    // Call expect.
    expect(config).toMatchObject({
      // Property issuer: 'http://localhost:8080/realms/northwind'.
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
    // Checks that oauth.tryLoginCodeFlow was called.
    expect(oauth.tryLoginCodeFlow).toHaveBeenCalled();
    // Checks that oauth.setupAutomaticSilentRefresh was called.
    expect(oauth.setupAutomaticSilentRefresh).toHaveBeenCalled();
    // Checks that service.status() is 'ready'.
    expect(service.status()).toBe('ready');
  });

  // Test: reports unavailable when the discovery document cannot be loaded.
  it('reports unavailable when the discovery document cannot be loaded', async () => {
    // Keycloak cannot be reached.
    oauth.loadDiscoveryDocument.mockRejectedValue(new Error('network'));

    // Call init on service.
    await service.init();

    // The app says so instead of looping on redirects, and does not even try the login callback.
    expect(service.status()).toBe('unavailable');
    // Checks that oauth.tryLoginCodeFlow not was called.
    expect(oauth.tryLoginCodeFlow).not.toHaveBeenCalled();
  });

  // Test: removes the iss and session_state callback parameters from the address bar.
  it('removes the iss and session_state callback parameters from the address bar', async () => {
    // Remember the address, pretend we came back from Keycloak with extra parameters, and restore it afterwards.
    const original = location.pathname + location.search + location.hash;
    // Call replaceState on history.
    history.replaceState(
      null,
      '',
      '/tasks?iss=http%3A%2F%2Fkc%2Frealms%2Fx&session_state=abc&status=TODO',
    );
    try {
      // Call init on service.
      await service.init();

      // Only our own parameter (status) remains in the address bar.
      expect(location.pathname).toBe('/tasks');
      // Checks that location.search is '?status=TODO'.
      expect(location.search).toBe('?status=TODO');
      // Always runs, even after an error: cleanup.
    } finally {
      // Call replaceState on history.
      history.replaceState(null, '', original);
    }
  });

  // Test: still becomes ready when the login callback is invalid.
  it('still becomes ready when the login callback is invalid', async () => {
    // A stale or forged callback must not crash the app; the guard will start a new login.
    oauth.tryLoginCodeFlow.mockRejectedValue(new Error('invalid state'));

    // Call init on service.
    await service.init();

    // Checks that service.status() is 'ready'.
    expect(service.status()).toBe('ready');
  });

  // Test: derives user and role from the tokens.
  it('derives user and role from the tokens', () => {
    // Call mockReturnValue on oauth.hasValidAccessToken.
    oauth.hasValidAccessToken.mockReturnValue(true);
    // Call mockReturnValue on oauth.getAccessToken.
    oauth.getAccessToken.mockReturnValue(fakeJwt({ realm_access: { roles: ['assigner'] } }));
    // Greek letters check that non-ASCII names survive.
    oauth.getIdentityClaims.mockReturnValue({
      // Property name: 'Αλίκη Anderson'.
      name: 'Αλίκη Anderson',
      preferred_username: 'alice',
    });
    oauth.events.next({ type: 'token_received' } as OAuthEvent);

    // Call expect.
    expect(service.user()).toEqual({
      // Property username: 'alice'.
      username: 'alice',
      fullName: 'Αλίκη Anderson',
      role: 'ASSIGNER',
    });
    expect(service.isAssigner()).toBe(true);
  });

  // Test: has no user when signed out.
  it('has no user when signed out', () => {
    // Nobody signed in: no user, no role, and certainly not an assigner.
    expect(service.user()).toBeNull();
    // Checks that service.role() is null.
    expect(service.role()).toBeNull();
    // Checks that service.isAssigner() is false.
    expect(service.isAssigner()).toBe(false);
  });

  // Test: renews an expired access token with the refresh token.
  it('renews an expired access token with the refresh token', async () => {
    // The access token expired but a refresh token exists; a successful refresh makes the token valid.
    oauth.getRefreshToken.mockReturnValue('refresh');
    // Call mockImplementation on oauth.refreshToken.
    oauth.refreshToken.mockImplementation(async () => {
      // Call mockReturnValue on oauth.hasValidAccessToken.
      oauth.hasValidAccessToken.mockReturnValue(true);
      // Gives back {}.
      return {};
    });

    // Checks that await service.ensureAuthenticated() is true.
    expect(await service.ensureAuthenticated()).toBe(true);
  });

  // Test: is not authenticated when refreshing fails.
  it('is not authenticated when refreshing fails', async () => {
    // Call mockReturnValue on oauth.getRefreshToken.
    oauth.getRefreshToken.mockReturnValue('refresh');
    // Keycloak rejects the refresh token (for example the session ended).
    oauth.refreshToken.mockRejectedValue(new Error('invalid_grant'));

    // Checks that await service.ensureAuthenticated() is false.
    expect(await service.ensureAuthenticated()).toBe(false);
  });

  // Test: only exposes the access token while it is valid.
  it('only exposes the access token while it is valid', () => {
    // An expired token must never be handed out.
    oauth.getAccessToken.mockReturnValue('token');
    // Checks that service.accessToken() is null.
    expect(service.accessToken()).toBeNull();
    // Call mockReturnValue on oauth.hasValidAccessToken.
    oauth.hasValidAccessToken.mockReturnValue(true);
    // Checks that service.accessToken() is 'token'.
    expect(service.accessToken()).toBe('token');
  });

  // Test: shares one refresh request between concurrent callers.
  it('shares one refresh request between concurrent callers', async () => {
    // Call mockReturnValue on oauth.getRefreshToken.
    oauth.getRefreshToken.mockReturnValue('refresh');
    // The fake refresh stays pending until the test calls finish().
    let finish: () => void = () => undefined;
    // Call mockImplementation on oauth.refreshToken.
    oauth.refreshToken.mockImplementation(
      () =>
        new Promise<void>((resolve) => {
          // Set finish to () => { ...
          finish = () => {
            // Call mockReturnValue on oauth.hasValidAccessToken.
            oauth.hasValidAccessToken.mockReturnValue(true);
            // Call mockReturnValue on oauth.getAccessToken.
            oauth.getAccessToken.mockReturnValue('fresh');
            // Call resolve.
            resolve();
          };
        }),
    );

    // Two callers ask at the same time...
    const first = service.validAccessToken();
    // Local value second: service.refreshAccessToken()
    const second = service.refreshAccessToken();
    // Call resolve on Promise.
    await Promise.resolve();
    // Call finish.
    finish();

    // Checks that await first is 'fresh'.
    expect(await first).toBe('fresh');
    // Checks that await second is true.
    expect(await second).toBe(true);
    // ...but only one request goes to Keycloak (refresh tokens may be single-use).
    expect(oauth.refreshToken).toHaveBeenCalledOnce();
  });

  // Test: starts the login redirect only once.
  it('starts the login redirect only once', () => {
    // Calling login twice (two failing requests) must not start two redirects.
    service.login();
    // Call login on service.
    service.login();
    // Checks that oauth.initCodeFlow to have been called once.
    expect(oauth.initCodeFlow).toHaveBeenCalledOnce();
  });

  // Test: delegates login and logout to the OIDC library.
  it('delegates login and logout to the OIDC library', () => {
    // Call login on service.
    service.login();
    // Call logout on service.
    service.logout();
    // Checks that oauth.initCodeFlow was called.
    expect(oauth.initCodeFlow).toHaveBeenCalled();
    // Checks that oauth.logOut was called.
    expect(oauth.logOut).toHaveBeenCalled();
  });
});

// The pure function that turns Keycloak role names into the app's role.
describe('roleFromClaims', () => {
  // Test: maps realm roles to the application role.
  it('maps realm roles to the application role', () => {
    // Checks that roleFromClaims({ realm_access: { roles:... is 'ASSIGNEE'.
    expect(roleFromClaims({ realm_access: { roles: ['assignee'] } })).toBe('ASSIGNEE');
    // Call expect.
    expect(roleFromClaims({ realm_access: { roles: ['offline_access', 'assigner'] } })).toBe(
      'ASSIGNER',
    );
    // Unknown roles and missing claims give no application role.
    expect(roleFromClaims({ realm_access: { roles: ['other'] } })).toBeNull();
    // Checks that roleFromClaims({}) is null.
    expect(roleFromClaims({})).toBeNull();
  });
});
