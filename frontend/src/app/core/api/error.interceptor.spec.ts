// Angular HTTP client and interceptors: HttpClient, provideHttpClient, withInterceptors.
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
// Angular fake HTTP backend for tests: HttpTestingController, provideHttpClientTesting.
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
// Angular test helpers (TestBed and friends): TestBed.
import { TestBed } from '@angular/core/testing';
// Our own code from ../notifications/notifier: Notifier.
import { Notifier } from '../notifications/notifier';
// Our own code from ./error.interceptor: errorInterceptor.
import { errorInterceptor } from './error.interceptor';

describe('errorInterceptor', () => {
  // http sends requests; controller lets the test answer them without a real network.
  let http: HttpClient;
  let controller: HttpTestingController;
  // Fake notifier: spies for the toast messages.
  const notifier = { error: vi.fn(), info: vi.fn() };

  beforeEach(() => {
    notifier.error.mockReset();
    TestBed.configureTestingModule({
      providers: [
        // The HTTP client with only the interceptor under test, backed by the test controller.
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        { provide: Notifier, useValue: notifier },
      ],
    });
    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
  });

  // Fails the test if a request was left unanswered.
  afterEach(() => controller.verify());

  // Sends a GET and makes the "server" answer with the given error status; returns the error the caller sees.
  function fail(status: number, url = '/api/tasks'): unknown {
    let received: unknown;
    http.get(url).subscribe({ error: (e: unknown) => (received = e) });
    const request = controller.expectOne(url);
    // Status 0 simulates a network failure (no response at all).
    if (status === 0) {
      request.error(new ProgressEvent('error'), { status: 0 });
    } else {
      request.flush({ status }, { status, statusText: 'x' });
    }
    return received;
  }

  it('shows "not allowed" on 403', () => {
    fail(403);
    expect(notifier.error).toHaveBeenCalledWith('You are not allowed to do that.');
  });

  it('shows a message on network errors and 500', () => {
    fail(0);
    fail(500);
    expect(notifier.error).toHaveBeenCalledTimes(2);
  });

  it('leaves errors the screens handle themselves alone', () => {
    // The error must still reach the caller (defined) but no toast is shown.
    for (const status of [400, 401, 404, 409, 503]) {
      expect(fail(status)).toBeDefined();
    }
    expect(notifier.error).not.toHaveBeenCalled();
  });

  it('ignores non-API requests', () => {
    // A failing call to Keycloak (not our API) must stay silent.
    fail(500, 'http://localhost:8080/realms/northwind/protocol/openid-connect/token');
    expect(notifier.error).not.toHaveBeenCalled();
  });
});
