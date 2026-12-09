import {
  HttpClient,
  HttpErrorResponse,
  provideHttpClient,
  withInterceptors,
} from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { authInterceptor, isApiUrl } from './auth.interceptor';
import { AuthService } from './auth.service';

/** Lets promise-based token lookups settle so the request reaches the testing backend. */
const settle = () => new Promise<void>((resolve) => setTimeout(resolve));

/**
 * Stand-in for AuthService: `token` is the current valid token (null = expired), `refreshTo` is
 * what a refresh yields (null = refresh fails). Refresh and login are single-flight / once, like
 * the real service.
 */
class FakeAuth {
  token: string | null = 'access-token';
  refreshTo: string | null = null;
  refreshCalls = 0;
  loginCalls = 0;
  private inFlight: Promise<boolean> | null = null;
  private loginStarted = false;

  accessToken(): string | null {
    return this.token;
  }
  async validAccessToken(): Promise<string | null> {
    if (!this.token) {
      await this.refreshAccessToken();
    }
    return this.token;
  }
  refreshAccessToken(): Promise<boolean> {
    this.inFlight ??= Promise.resolve().then(() => {
      this.refreshCalls++;
      this.token = this.refreshTo;
      this.inFlight = null;
      return this.token !== null;
    });
    return this.inFlight;
  }
  login(): void {
    if (!this.loginStarted) {
      this.loginStarted = true;
      this.loginCalls++;
    }
  }
}

describe('authInterceptor', () => {
  let http: HttpClient;
  let controller: HttpTestingController;
  let auth: FakeAuth;

  beforeEach(() => {
    auth = new FakeAuth();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: auth },
      ],
    });
    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  async function authorizationFor(url: string): Promise<string | null> {
    http.get(url).subscribe();
    await settle();
    const request = controller.expectOne(url);
    request.flush({});
    return request.request.headers.get('Authorization');
  }

  it('adds the bearer token to same-origin /api requests', async () => {
    expect(await authorizationFor('/api/tasks')).toBe('Bearer access-token');
    expect(await authorizationFor('/api/me')).toBe('Bearer access-token');
  });

  it.each([
    'http://localhost:8080/realms/northwind/protocol/openid-connect/token',
    'https://evil.example/api',
    'https://evil.example/api/tasks',
    '//evil.example/api/tasks',
    '/apix/tasks',
    '/assets/config.json',
  ])('never sends the token to %s', async (url) => {
    expect(await authorizationFor(url)).toBeNull();
  });

  it('refreshes an expired token before sending the request', async () => {
    auth.token = null;
    auth.refreshTo = 'fresh-token';

    expect(await authorizationFor('/api/tasks')).toBe('Bearer fresh-token');
    expect(auth.refreshCalls).toBe(1);
  });

  it('sends no header when the token is expired and cannot be refreshed', async () => {
    auth.token = null;
    expect(await authorizationFor('/api/tasks')).toBeNull();
  });

  describe('on 401', () => {
    const unauthorized = { status: 401, statusText: 'Unauthorized' };

    it('refreshes once and retries the request with the new token', async () => {
      auth.refreshTo = 'fresh-token';
      let result: unknown;
      http.get('/api/tasks').subscribe((body) => (result = body));
      await settle();

      controller.expectOne('/api/tasks').flush({ status: 401 }, unauthorized);
      await settle();
      const retry = controller.expectOne('/api/tasks');
      expect(retry.request.headers.get('Authorization')).toBe('Bearer fresh-token');
      retry.flush(['ok']);

      expect(result).toEqual(['ok']);
      expect(auth.loginCalls).toBe(0);
    });

    it('starts the login when the retry is also rejected', async () => {
      auth.refreshTo = 'fresh-token';
      let error: unknown;
      http.get('/api/tasks').subscribe({ error: (e: unknown) => (error = e) });
      await settle();

      controller.expectOne('/api/tasks').flush({ status: 401 }, unauthorized);
      await settle();
      controller.expectOne('/api/tasks').flush({ status: 401 }, unauthorized);

      expect((error as HttpErrorResponse).status).toBe(401);
      expect(auth.loginCalls).toBe(1);
    });

    it('refreshes and logs in only once when several requests fail together', async () => {
      const errors: unknown[] = [];
      for (const url of ['/api/tasks', '/api/me', '/api/users/assignees']) {
        http.get(url).subscribe({ error: (e: unknown) => errors.push(e) });
      }
      await settle();

      for (const request of controller.match((r) => r.url.startsWith('/api'))) {
        request.flush({ status: 401 }, unauthorized);
      }
      await settle();

      expect(errors.length).toBe(3);
      expect(auth.refreshCalls).toBe(1);
      expect(auth.loginCalls).toBe(1);
    });

    it('passes other errors through without refreshing', async () => {
      let error: unknown;
      http.get('/api/tasks').subscribe({ error: (e: unknown) => (error = e) });
      await settle();

      controller.expectOne('/api/tasks').flush({ status: 403 }, { status: 403, statusText: 'x' });

      expect((error as HttpErrorResponse).status).toBe(403);
      expect(auth.refreshCalls).toBe(0);
      expect(auth.loginCalls).toBe(0);
    });
  });
});

describe('isApiUrl', () => {
  it('matches only relative /api paths', () => {
    expect(isApiUrl('/api')).toBe(true);
    expect(isApiUrl('/api?x=1')).toBe(true);
    expect(isApiUrl('/api/tasks/1')).toBe(true);
    expect(isApiUrl('/apiary')).toBe(false);
    expect(isApiUrl('http://localhost:4200/api/tasks')).toBe(false);
  });
});
