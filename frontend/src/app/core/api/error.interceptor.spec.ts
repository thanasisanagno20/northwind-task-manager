import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Notifier } from '../notifications/notifier';
import { errorInterceptor } from './error.interceptor';

describe('errorInterceptor', () => {
  let http: HttpClient;
  let controller: HttpTestingController;
  const notifier = { error: vi.fn(), info: vi.fn() };

  beforeEach(() => {
    notifier.error.mockReset();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        { provide: Notifier, useValue: notifier },
      ],
    });
    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  function fail(status: number, url = '/api/tasks'): unknown {
    let received: unknown;
    http.get(url).subscribe({ error: (e: unknown) => (received = e) });
    const request = controller.expectOne(url);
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
    for (const status of [400, 401, 404, 409, 503]) {
      expect(fail(status)).toBeDefined();
    }
    expect(notifier.error).not.toHaveBeenCalled();
  });

  it('ignores non-API requests', () => {
    fail(500, 'http://localhost:8080/realms/northwind/protocol/openid-connect/token');
    expect(notifier.error).not.toHaveBeenCalled();
  });
});
