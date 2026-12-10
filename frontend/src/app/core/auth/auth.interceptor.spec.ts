// The HTTP testing tools: a client with only our interceptor, and a fake server to answer requests.
import {
  // Item: HttpClient.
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
  // Set loginCalls to 0.
  loginCalls = 0;
  // Shared refresh promise: concurrent callers must reuse it (single flight).
  private inFlight: Promise<boolean> | null = null;
  // Login may start only once.
  private loginStarted = false;

  // Call access token.
  accessToken(): string | null {
    // Gives back this.token.
    return this.token;
  }
  // Method: valid access token.
  async validAccessToken(): Promise<string | null> {
    // Expired: try to refresh before answering.
    if (!this.token) {
      // Call refreshAccessToken on this.
      await this.refreshAccessToken();
    }
    // Gives back this.token.
    return this.token;
  }
  // Call refresh access token.
  refreshAccessToken(): Promise<boolean> {
    // "??=" creates the promise only if none is running, so parallel callers share one refresh.
    this.inFlight ??= Promise.resolve().then(() => {
      // Count one more this.refreshCalls.
      this.refreshCalls++;
      // Store this.refreshTo in token.
      this.token = this.refreshTo;
      // Store null in inFlight.
      this.inFlight = null;
      // Gives back this.token !== null.
      return this.token !== null;
    });
    // Gives back this.inFlight.
    return this.inFlight;
  }
  // Call login.
  login(): void {
    // Condition: !this.loginStarted.
    if (!this.loginStarted) {
      // Store true in loginStarted.
      this.loginStarted = true;
      // Count one more this.loginCalls.
      this.loginCalls++;
    }
  }
}

// Test group: authInterceptor.
describe('authInterceptor', () => {
  // Client, fake server and fake auth service of the current test.
  let http: HttpClient;
  // Variable controller (HttpTestingController), filled in before each test.
  let controller: HttpTestingController;
  // Variable auth (FakeAuth), filled in before each test.
  let auth: FakeAuth;

  // Runs before every test in this group.
  beforeEach(() => {
    // Set auth to new FakeAuth().
    auth = new FakeAuth();
    // Call configureTestingModule on TestBed.
    TestBed.configureTestingModule({
      // Services this test or component provides.
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: auth },
      ],
    });
    http = TestBed.inject(HttpClient);
    // Set controller to TestBed.inject(HttpTestingController).
    controller = TestBed.inject(HttpTestingController);
  });

  // Fails the test if a request stays unanswered.
  afterEach(() => controller.verify());

  // Sends a GET and returns the Authorization header the interceptor attached (null if none).
  async function authorizationFor(url: string): Promise<string | null> {
    // Call get on http.
    http.get(url).subscribe();
    // Wait until pending promises are done.
    await settle();
    // Local value request: controller.expectOne(url)
    const request = controller.expectOne(url);
    // Answer the pending request with this body.
    request.flush({});
    // Gives back request.request.headers.get('Authorization').
    return request.request.headers.get('Authorization');
  }

  // Test: adds the bearer token to same-origin /api requests.
  it('adds the bearer token to same-origin /api requests', async () => {
    // Our own API gets the token.
    expect(await authorizationFor('/api/tasks')).toBe('Bearer access-token');
    // Checks that await authorizationFor('/api/me') is 'Bearer access-token'.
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
    // Checks that await authorizationFor(url) is null.
    expect(await authorizationFor(url)).toBeNull();
  });

  // Test: refreshes an expired token before sending the request.
  it('refreshes an expired token before sending the request', async () => {
    // Expired token, but a refresh would succeed.
    auth.token = null;
    // Set auth.refreshTo to 'fresh-token'.
    auth.refreshTo = 'fresh-token';

    // Checks that await authorizationFor('/api/tasks') is 'Bearer fresh-token'.
    expect(await authorizationFor('/api/tasks')).toBe('Bearer fresh-token');
    // Checks that auth.refreshCalls is 1.
    expect(auth.refreshCalls).toBe(1);
  });

  // Test: sends no header when the token is expired and cannot be refreshed.
  it('sends no header when the token is expired and cannot be refreshed', async () => {
    // Expired and the refresh fails: the request goes out without a header (the server answers 401).
    auth.token = null;
    // Checks that await authorizationFor('/api/tasks') is null.
    expect(await authorizationFor('/api/tasks')).toBeNull();
  });

  // Test group: on 401.
  describe('on 401', () => {
    // The answer options for a fake 401 response.
    const unauthorized = { status: 401, statusText: 'Unauthorized' };

    // Test: refreshes once and retries the request with the new token.
    it('refreshes once and retries the request with the new token', async () => {
      // Set auth.refreshTo to 'fresh-token'.
      auth.refreshTo = 'fresh-token';
      // Variable result (unknown), filled in before each test.
      let result: unknown;
      // Call get on http.
      http.get('/api/tasks').subscribe((body) => (result = body));
      // Wait until pending promises are done.
      await settle();

      // First attempt: the server rejects the token.
      controller.expectOne('/api/tasks').flush({ status: 401 }, unauthorized);
      // Wait until pending promises are done.
      await settle();
      // The interceptor refreshed and sent the same request again with the new token.
      const retry = controller.expectOne('/api/tasks');
      // Checks that retry.request.headers.get('Authorizatio... is 'Bearer fresh-token'.
      expect(retry.request.headers.get('Authorization')).toBe('Bearer fresh-token');
      // Answer the pending request with this body.
      retry.flush(['ok']);

      // The caller never noticed the problem, and no login redirect was needed.
      expect(result).toEqual(['ok']);
      // Checks that auth.loginCalls is 0.
      expect(auth.loginCalls).toBe(0);
    });

    // Test: starts the login when the retry is also rejected.
    it('starts the login when the retry is also rejected', async () => {
      // Set auth.refreshTo to 'fresh-token'.
      auth.refreshTo = 'fresh-token';
      // Variable error (unknown), filled in before each test.
      let error: unknown;
      // Call get on http.
      http.get('/api/tasks').subscribe({ error: (e: unknown) => (error = e) });
      // Wait until pending promises are done.
      await settle();

      // Expect exactly one HTTP request to '/api/tasks'.
      controller.expectOne('/api/tasks').flush({ status: 401 }, unauthorized);
      // Wait until pending promises are done.
      await settle();
      // The retry is rejected too: give up and send the user to log in again.
      controller.expectOne('/api/tasks').flush({ status: 401 }, unauthorized);

      // Checks that (error as HttpErrorResponse).status is 401.
      expect((error as HttpErrorResponse).status).toBe(401);
      // Checks that auth.loginCalls is 1.
      expect(auth.loginCalls).toBe(1);
    });

    // Test: refreshes and logs in only once when several requests fail together.
    it('refreshes and logs in only once when several requests fail together', async () => {
      // Three parallel requests all get 401: only ONE refresh and ONE login may happen.
      const errors: unknown[] = [];
      // Loop: const url of ['/api/tasks', '/api/me', '/api/users/ass....
      for (const url of ['/api/tasks', '/api/me', '/api/users/assignees']) {
        // Call get on http.
        http.get(url).subscribe({ error: (e: unknown) => errors.push(e) });
      }
      // Wait until pending promises are done.
      await settle();

      // match() returns every pending request with a matching URL.
      for (const request of controller.match((r) => r.url.startsWith('/api'))) {
        // Answer the pending request with this body.
        request.flush({ status: 401 }, unauthorized);
      }
      // Wait until pending promises are done.
      await settle();

      // Checks that errors.length is 3.
      expect(errors.length).toBe(3);
      // Checks that auth.refreshCalls is 1.
      expect(auth.refreshCalls).toBe(1);
      // Checks that auth.loginCalls is 1.
      expect(auth.loginCalls).toBe(1);
    });

    // Test: passes other errors through without refreshing.
    it('passes other errors through without refreshing', async () => {
      // Variable error (unknown), filled in before each test.
      let error: unknown;
      // Call get on http.
      http.get('/api/tasks').subscribe({ error: (e: unknown) => (error = e) });
      // Wait until pending promises are done.
      await settle();

      // 403 is not an authentication problem: no refresh, no login.
      controller.expectOne('/api/tasks').flush({ status: 403 }, { status: 403, statusText: 'x' });

      // Checks that (error as HttpErrorResponse).status is 403.
      expect((error as HttpErrorResponse).status).toBe(403);
      // Checks that auth.refreshCalls is 0.
      expect(auth.refreshCalls).toBe(0);
      // Checks that auth.loginCalls is 0.
      expect(auth.loginCalls).toBe(0);
    });
  });
});

// The URL check decides who may receive the token, so it is tested separately.
describe('isApiUrl', () => {
  // Test: matches only relative /api paths.
  it('matches only relative /api paths', () => {
    // Checks that isApiUrl('/api') is true.
    expect(isApiUrl('/api')).toBe(true);
    // Checks that isApiUrl('/api?x=1') is true.
    expect(isApiUrl('/api?x=1')).toBe(true);
    // Checks that isApiUrl('/api/tasks/1') is true.
    expect(isApiUrl('/api/tasks/1')).toBe(true);
    // Look-alikes and absolute URLs are not ours.
    expect(isApiUrl('/apiary')).toBe(false);
    // Checks that isApiUrl('http://localhost:4200/api/tas... is false.
    expect(isApiUrl('http://localhost:4200/api/tasks')).toBe(false);
  });
});
