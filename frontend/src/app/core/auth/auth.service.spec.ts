import { TestBed } from '@angular/core/testing';
import { OAuthEvent, OAuthService } from 'angular-oauth2-oidc';
import { Subject } from 'rxjs';
import { CurrentUser } from '../api/models';
import { UserApi } from '../api/user-api';
import { AuthService, roleFromClaims } from './auth.service';

/** Builds an unsigned JWT with the given payload (the client never verifies signatures). */
function fakeJwt(payload: object): string {
  const json = new TextEncoder().encode(JSON.stringify(payload));
  const base64 = btoa(String.fromCharCode(...json));
  return `e30.${base64.replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')}.sig`;
}

describe('AuthService', () => {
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
  let service: AuthService;
  let me: Subject<CurrentUser>;

  beforeEach(() => {
    oauth = {
      events: new Subject<OAuthEvent>(),
      configure: vi.fn(),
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
        { provide: OAuthService, useValue: oauth },
        { provide: UserApi, useValue: { me: () => me } },
      ],
    });
    service = TestBed.inject(AuthService);
  });

  function signInAs(roles: string[], claims: object): void {
    oauth.hasValidAccessToken.mockReturnValue(true);
    oauth.getAccessToken.mockReturnValue(fakeJwt({ realm_access: { roles } }));
    oauth.getIdentityClaims.mockReturnValue(claims);
    oauth.events.next({ type: 'token_received' } as OAuthEvent);
  }

  it('prefers the role from /api/me over the token claims once loaded', () => {
    signInAs(['assignee'], { name: 'Alice Anderson', preferred_username: 'alice' });
    expect(service.role()).toBe('ASSIGNEE');

    service.loadCurrentUser();
    me.next({ id: 'u1', username: 'alice', fullName: 'Alice A.', role: 'ASSIGNER' });

    expect(service.user()).toEqual({ username: 'alice', fullName: 'Alice A.', role: 'ASSIGNER' });
    expect(service.isAssigner()).toBe(true);
  });

  it('keeps the token claims when /api/me fails', () => {
    signInAs(['assignee'], { name: 'Bob Brown', preferred_username: 'bob' });

    service.loadCurrentUser();
    me.error(new Error('500'));

    expect(service.user()?.fullName).toBe('Bob Brown');
  });

  it('configures code flow with PKCE, exact redirect URIs and refresh-token renewal', async () => {
    await service.init();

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
    expect(config.disablePKCE).toBeFalsy();
    expect(oauth.tryLoginCodeFlow).toHaveBeenCalled();
    expect(oauth.setupAutomaticSilentRefresh).toHaveBeenCalled();
    expect(service.status()).toBe('ready');
  });

  it('reports unavailable when the discovery document cannot be loaded', async () => {
    oauth.loadDiscoveryDocument.mockRejectedValue(new Error('network'));

    await service.init();

    expect(service.status()).toBe('unavailable');
    expect(oauth.tryLoginCodeFlow).not.toHaveBeenCalled();
  });

  it('removes the iss and session_state callback parameters from the address bar', async () => {
    const original = location.pathname + location.search + location.hash;
    history.replaceState(null, '', '/tasks?iss=http%3A%2F%2Fkc%2Frealms%2Fx&session_state=abc&status=TODO');
    try {
      await service.init();

      expect(location.pathname).toBe('/tasks');
      expect(location.search).toBe('?status=TODO');
    } finally {
      history.replaceState(null, '', original);
    }
  });

  it('still becomes ready when the login callback is invalid', async () => {
    oauth.tryLoginCodeFlow.mockRejectedValue(new Error('invalid state'));

    await service.init();

    expect(service.status()).toBe('ready');
  });

  it('derives user and role from the tokens', () => {
    oauth.hasValidAccessToken.mockReturnValue(true);
    oauth.getAccessToken.mockReturnValue(fakeJwt({ realm_access: { roles: ['assigner'] } }));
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
    expect(service.user()).toBeNull();
    expect(service.role()).toBeNull();
    expect(service.isAssigner()).toBe(false);
  });

  it('renews an expired access token with the refresh token', async () => {
    oauth.getRefreshToken.mockReturnValue('refresh');
    oauth.refreshToken.mockImplementation(async () => {
      oauth.hasValidAccessToken.mockReturnValue(true);
      return {};
    });

    expect(await service.ensureAuthenticated()).toBe(true);
  });

  it('is not authenticated when refreshing fails', async () => {
    oauth.getRefreshToken.mockReturnValue('refresh');
    oauth.refreshToken.mockRejectedValue(new Error('invalid_grant'));

    expect(await service.ensureAuthenticated()).toBe(false);
  });

  it('only exposes the access token while it is valid', () => {
    oauth.getAccessToken.mockReturnValue('token');
    expect(service.accessToken()).toBeNull();
    oauth.hasValidAccessToken.mockReturnValue(true);
    expect(service.accessToken()).toBe('token');
  });

  it('shares one refresh request between concurrent callers', async () => {
    oauth.getRefreshToken.mockReturnValue('refresh');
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

    const first = service.validAccessToken();
    const second = service.refreshAccessToken();
    await Promise.resolve();
    finish();

    expect(await first).toBe('fresh');
    expect(await second).toBe(true);
    expect(oauth.refreshToken).toHaveBeenCalledOnce();
  });

  it('starts the login redirect only once', () => {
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

describe('roleFromClaims', () => {
  it('maps realm roles to the application role', () => {
    expect(roleFromClaims({ realm_access: { roles: ['assignee'] } })).toBe('ASSIGNEE');
    expect(roleFromClaims({ realm_access: { roles: ['offline_access', 'assigner'] } })).toBe(
      'ASSIGNER',
    );
    expect(roleFromClaims({ realm_access: { roles: ['other'] } })).toBeNull();
    expect(roleFromClaims({})).toBeNull();
  });
});
