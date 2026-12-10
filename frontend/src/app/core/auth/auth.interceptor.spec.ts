// The HTTP testing tools: a client with only our interceptor, and a fake server to answer requests.
import {
  HttpClient,
  HttpErrorResponse,
  provideHttpClient,
  withInterceptors,
} from '@angular/common/http';
// Angular fake HTTP backend for tests: HttpTestingController, provideHttpClientTesting.
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
// Angular test helpers (TestBed and friends): TestBed.
import { TestBed } from '@angular/core/testing';
// Our own code from ./auth.interceptor: authInterceptor, isApiUrl.
import { authInterceptor, isApiUrl } from './auth.interceptor';
// Our own code from ./auth.service: AuthService.
import { AuthService } from './auth.service';

/** Lets promise-based token lookups settle so the request reaches the testing backend. */
// (The interceptor waits for a promise before sending, so tests wait one tick too.)
const settle = () => new Promise<void>((resolve) => setTimeout(resolve));

/**
 * Stand-in for AuthService: `token` is the current valid token (null = expired), `refreshTo` is
 * what a refresh yields (null = refresh fails). Refresh and login are single-flight / once, like
 * the real service.
 */
class FakeAuth {
  // The token currently "valid" (null = expired).
  token: string | null = 'access-token';
  // The token a refresh would produce (null = the refresh fails).
  refreshTo: string | null = null;
  // Counters the tests assert on.
  refreshCalls = 0;
  loginCalls = 0;
  // Shared refresh promise: concurrent callers must reuse it (single flight).
  private inFlight: Promise<boolean> | null = null;
  // Login may start only once.
  private loginStarted = false;

  accessToken(): string | null {
    return this.token;
  }
  async validAccessToken(): Promise<string | null> {
    // Expired: try to refresh before answering.
    if (!this.token) {
      await this.refreshAccessToken();
    }
    return this.token;
  }
  refreshAccessToken(): Promise<boolean> {
    // "??=" creates the promise only if none is running, so parallel callers share one refresh.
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
  // Client, fake server and fake auth service of the current test.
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

  // Fails the test if a request stays unanswered.
  afterEach(() => controller.verify());

  // Sends a GET and returns the Authorization header the interceptor attached (null if none).
  async function authorizationFor(url: string): Promise<string | null> {
    http.get(url).subscribe();
    await settle();
    const request = controller.expectOne(url);
    request.flush({});
    return request.request.headers.get('Authorization');
  }

  it('adds the bearer token to same-origin /api requests', async () => {
    // Our own API gets the token.
    expect(await authorizationFor('/api/tasks')).toBe('Bearer access-token');
    expect(await authorizationFor('/api/me')).toBe('Bearer access-token');
  });

  // Anything that is not a relative /api URL must never receive the token (it could leak to another site).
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
    // Expired token, but a refresh would succeed.
    auth.token = null;
    auth.refreshTo = 'fresh-token';

    expect(await authorizationFor('/api/tasks')).toBe('Bearer fresh-token');
    expect(auth.refreshCalls).toBe(1);
  });

  it('sends no header when the token is expired and cannot be refreshed', async () => {
    // Expired and the refresh fails: the request goes out without a header (the server answers 401).
    auth.token = null;
    expect(await authorizationFor('/api/tasks')).toBeNull();
  });

  describe('on 401', () => {
    // The answer options for a fake 401 response.
    const unauthorized = { status: 401, statusText: 'Unauthorized' };

    it('refreshes once and retries the request with the new token', async () => {
      auth.refreshTo = 'fresh-token';
      let result: unknown;
      http.get('/api/tasks').subscribe((body) => (result = body));
      await settle();

      // First attempt: the server rejects the token.
      controller.expectOne('/api/tasks').flush({ status: 401 }, unauthorized);
      await settle();
      // The interceptor refreshed and sent the same request again with the new token.
      const retry = controller.expectOne('/api/tasks');
      expect(retry.request.headers.get('Authorization')).toBe('Bearer fresh-token');
      retry.flush(['ok']);

      // The caller never noticed the problem, and no login redirect was needed.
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
      // The retry is rejected too: give up and send the user to log in again.
      controller.expectOne('/api/tasks').flush({ status: 401 }, unauthorized);

      expect((error as HttpErrorResponse).status).toBe(401);
      expect(auth.loginCalls).toBe(1);
    });

    it('refreshes and logs in only once when several requests fail together', async () => {
      // Three parallel requests all get 401: only ONE refresh and ONE login may happen.
      const errors: unknown[] = [];
      for (const url of ['/api/tasks', '/api/me', '/api/users/assignees']) {
        http.get(url).subscribe({ error: (e: unknown) => errors.push(e) });
      }
      await settle();

      // match() returns every pending request with a matching URL.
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

      // 403 is not an authentication problem: no refresh, no login.
      controller.expectOne('/api/tasks').flush({ status: 403 }, { status: 403, statusText: 'x' });

      expect((error as HttpErrorResponse).status).toBe(403);
      expect(auth.refreshCalls).toBe(0);
      expect(auth.loginCalls).toBe(0);
    });
  });
});

// The URL check decides who may receive the token, so it is tested separately.
describe('isApiUrl', () => {
  it('matches only relative /api paths', () => {
    expect(isApiUrl('/api')).toBe(true);
    expect(isApiUrl('/api?x=1')).toBe(true);
    expect(isApiUrl('/api/tasks/1')).toBe(true);
    // Look-alikes and absolute URLs are not ours.
    expect(isApiUrl('/apiary')).toBe(false);
    expect(isApiUrl('http://localhost:4200/api/tasks')).toBe(false);
  });
});
