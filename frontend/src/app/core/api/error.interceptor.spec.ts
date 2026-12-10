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

// Test group: errorInterceptor.
describe('errorInterceptor', () => {
  // http sends requests; controller lets the test answer them without a real network.
  let http: HttpClient;
  // Variable controller (HttpTestingController), filled in before each test.
  let controller: HttpTestingController;
  // Fake notifier: spies for the toast messages.
  const notifier = { error: vi.fn(), info: vi.fn() };

  // Runs before every test in this group.
  beforeEach(() => {
    // Call mockReset on notifier.error.
    notifier.error.mockReset();
    // Call configureTestingModule on TestBed.
    TestBed.configureTestingModule({
      // Services this test or component provides.
      providers: [
        // The HTTP client with only the interceptor under test, backed by the test controller.
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        { provide: Notifier, useValue: notifier },
      ],
    });
    http = TestBed.inject(HttpClient);
    // Set controller to TestBed.inject(HttpTestingController).
    controller = TestBed.inject(HttpTestingController);
  });

  // Fails the test if a request was left unanswered.
  afterEach(() => controller.verify());

  // Sends a GET and makes the "server" answer with the given error status; returns the error the caller sees.
  function fail(status: number, url = '/api/tasks'): unknown {
    // Variable received (unknown), filled in before each test.
    let received: unknown;
    // Call get on http.
    http.get(url).subscribe({ error: (e: unknown) => (received = e) });
    // Local value request: controller.expectOne(url)
    const request = controller.expectOne(url);
    // Status 0 simulates a network failure (no response at all).
    if (status === 0) {
      // Call error on request.
      request.error(new ProgressEvent('error'), { status: 0 });
      // Otherwise:
    } else {
      // Answer the pending request with this body.
      request.flush({ status }, { status, statusText: 'x' });
    }
    // Gives back received.
    return received;
  }

  // Test: shows .
  it('shows "not allowed" on 403', () => {
    // Call fail.
    fail(403);
    // Checks that notifier.error was called with 'You are not allowed to do that.'.
    expect(notifier.error).toHaveBeenCalledWith('You are not allowed to do that.');
  });

  // Test: shows a message on network errors and 500.
  it('shows a message on network errors and 500', () => {
    // Call fail.
    fail(0);
    // Call fail.
    fail(500);
    // Checks that notifier.error was called 2 times.
    expect(notifier.error).toHaveBeenCalledTimes(2);
  });

  // Test: leaves errors the screens handle themselves alone.
  it('leaves errors the screens handle themselves alone', () => {
    // The error must still reach the caller (defined) but no toast is shown.
    for (const status of [400, 401, 404, 409, 503]) {
      // Checks that fail(status) is defined.
      expect(fail(status)).toBeDefined();
    }
    // Checks that notifier.error not was called.
    expect(notifier.error).not.toHaveBeenCalled();
  });

  // Test: ignores non-API requests.
  it('ignores non-API requests', () => {
    // A failing call to Keycloak (not our API) must stay silent.
    fail(500, 'http://localhost:8080/realms/northwind/protocol/openid-connect/token');
    // Checks that notifier.error not was called.
    expect(notifier.error).not.toHaveBeenCalled();
  });
});
