import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { AuthService } from './auth.service';

/**
 * True only for same-origin, relative API URLs (`/api` or `/api/...`, `/api?...`).
 * Absolute URLs — Keycloak, or a foreign host that happens to have an `/api` path — never match,
 * so the bearer token cannot leak to another origin (SEC-08).
 */
export function isApiUrl(url: string): boolean {
  return url === '/api' || url.startsWith('/api/') || url.startsWith('/api?');
}

function withToken(request: HttpRequest<unknown>, token: string | null): HttpRequest<unknown> {
  return token ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : request;
}

/**
 * Adds `Authorization: Bearer <access token>` to API requests. This is the only place a token is
 * attached: the OIDC library's own interceptor is disabled (`sendAccessToken: false`).
 *
 * - An expired access token is renewed with the refresh token before the request is sent
 *   (e.g. after the computer slept), instead of sending the request without a token.
 * - A 401 triggers one refresh and a single retry; only if that fails does the user go back to
 *   the login page, so open dialogs keep their input whenever the session can be renewed.
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  if (!isApiUrl(request.url)) {
    return next(request);
  }
  const auth = inject(AuthService);
  return from(auth.validAccessToken()).pipe(
    switchMap((token) => next(withToken(request, token))),
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse) || error.status !== 401) {
        return throwError(() => error);
      }
      return from(auth.refreshAccessToken()).pipe(
        switchMap((refreshed) => {
          if (!refreshed) {
            auth.login();
            return throwError(() => error);
          }
          return next(withToken(request, auth.accessToken())).pipe(
            catchError((retryError: unknown) => {
              if (retryError instanceof HttpErrorResponse && retryError.status === 401) {
                auth.login();
              }
              return throwError(() => retryError);
            }),
          );
        }),
      );
    }),
  );
};
