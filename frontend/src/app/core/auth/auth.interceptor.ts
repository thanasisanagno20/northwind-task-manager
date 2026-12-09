import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { AuthService } from './auth.service';

/**
 * True only for same-origin, relative API URLs (`/api` or `/api/...`, `/api?...`).
 * Absolute URLs — Keycloak, or a foreign host that happens to have an `/api` path — never match,
 * so the bearer token cannot leak to another origin (SEC-08).
 */
export function isApiUrl(url: string): boolean {
  return url === '/api' || url.startsWith('/api/') || url.startsWith('/api?');
}

/**
 * Adds `Authorization: Bearer <access token>` to API requests. This is the only place a token is
 * attached: the OIDC library's own interceptor is disabled (`sendAccessToken: false`).
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  if (!isApiUrl(request.url)) {
    return next(request);
  }
  const token = inject(AuthService).accessToken();
  if (!token) {
    return next(request);
  }
  return next(request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }));
};
