// Angular HTTP client and interceptors: HttpErrorResponse, HttpInterceptorFn, HttpRequest.
import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
// Angular core: inject.
import { inject } from '@angular/core';
// RxJS helpers: catchError handles errors in a stream, from() turns a Promise into a stream,
// switchMap continues with another stream, throwError re-raises an error.
import { catchError, from, switchMap, throwError } from 'rxjs';
// Our own code from ./auth.service: AuthService.
import { AuthService } from './auth.service';

/**
 * True only for same-origin, relative API URLs (`/api` or `/api/...`, `/api?...`).
 * Absolute URLs — Keycloak, or a foreign host that happens to have an `/api` path — never match,
 * so the bearer token cannot leak to another origin (SEC-08).
 */
export function isApiUrl(url: string): boolean {
  // Gives back url === '/api' || url.startsWith('/api/') || url.start....
  return url === '/api' || url.startsWith('/api/') || url.startsWith('/api?');
}

// Requests are immutable in Angular, so "adding a header" means making a modified copy.
function withToken(request: HttpRequest<unknown>, token: string | null): HttpRequest<unknown> {
  // Gives back token ? request.clone({ setHeaders: { Authorization: `....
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
  // Not our API (for example a request to Keycloak): pass through untouched, with no token.
  if (!isApiUrl(request.url)) {
    // Gives back next(request).
    return next(request);
  }
  // Local value auth: inject(AuthService)
  const auth = inject(AuthService);
  // First get a valid token (renewing it if needed), then send the request with it.
  return from(auth.validAccessToken()).pipe(
    switchMap((token) => next(withToken(request, token))),
    // If anything fails, decide whether it is a 401 we can recover from.
    catchError((error: unknown) => {
      // Any error other than 401 is passed on unchanged.
      if (!(error instanceof HttpErrorResponse) || error.status !== 401) {
        // Gives back throwError(() => error).
        return throwError(() => error);
      }
      // 401: try to renew the token once.
      return from(auth.refreshAccessToken()).pipe(
        switchMap((refreshed) => {
          // Renewal failed: the session is over, go to the login page and report the original error.
          if (!refreshed) {
            // Call login on auth.
            auth.login();
            // Gives back throwError(() => error).
            return throwError(() => error);
          }
          // Renewal worked: retry the same request exactly once with the new token.
          return next(withToken(request, auth.accessToken())).pipe(
            catchError((retryError: unknown) => {
              // Still 401 after renewing: log in again.
              if (retryError instanceof HttpErrorResponse && retryError.status === 401) {
                // Call login on auth.
                auth.login();
              }
              // Gives back throwError(() => retryError).
              return throwError(() => retryError);
            }),
          );
        }),
      );
    }),
  );
};
