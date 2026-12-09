import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { authInterceptor, isApiUrl } from './auth.interceptor';
import { AuthService } from './auth.service';

describe('authInterceptor', () => {
  let http: HttpClient;
  let controller: HttpTestingController;
  let token: string | null;

  beforeEach(() => {
    token = 'access-token';
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { accessToken: () => token } },
      ],
    });
    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  function authorizationFor(url: string): string | null {
    http.get(url).subscribe();
    const request = controller.expectOne(url);
    request.flush({});
    return request.request.headers.get('Authorization');
  }

  it('adds the bearer token to same-origin /api requests', () => {
    expect(authorizationFor('/api/tasks')).toBe('Bearer access-token');
    expect(authorizationFor('/api/me')).toBe('Bearer access-token');
  });

  it.each([
    'http://localhost:8080/realms/northwind/protocol/openid-connect/token',
    'https://evil.example/api',
    'https://evil.example/api/tasks',
    '//evil.example/api/tasks',
    '/apix/tasks',
    '/assets/config.json',
  ])('never sends the token to %s', (url) => {
    expect(authorizationFor(url)).toBeNull();
  });

  it('sends no header when there is no valid token', () => {
    token = null;
    expect(authorizationFor('/api/tasks')).toBeNull();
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
