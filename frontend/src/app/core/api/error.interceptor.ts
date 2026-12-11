// Angular HTTP client and interceptors: HttpErrorResponse, HttpInterceptorFn.
import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
// Angular core: inject.
import { inject } from '@angular/core';
// RxJS streams (Observables): catchError, throwError.
import { catchError, throwError } from 'rxjs';
// Reused so both interceptors agree on which URLs belong to our API.
import { isApiUrl } from '../auth/auth.interceptor';
// Shows a toast message to the user.
import { Notifier } from '../notifications/notifier';

/**
 * Handles API failures that mean the same thing on every screen, so components only deal with
 * the cases they can act on (400 field errors, 404, 409, 503):
 *
 * - 403: the role does not allow it → "not allowed" message.
 * - network failure (status 0) and 5xx other than 503 → generic message.
 *
 * 401 is not handled here: `authInterceptor` refreshes the token, retries once and only then
 * starts a new login. The error is always re-thrown so callers can stop spinners.
 */
export const errorInterceptor: HttpInterceptorFn = (request, next) => {
  // Only API calls are handled; everything else passes through.
  if (!isApiUrl(request.url)) {
    // Gives back next(request).
    return next(request);
  }
  // Local value notifier: inject(Notifier)
  const notifier = inject(Notifier);
  // Let the request proceed and watch its result for errors.
  return next(request).pipe(
    catchError((error: unknown) => {
      // Condition: error instanceof HttpErrorResponse.
      if (error instanceof HttpErrorResponse) {
        // Forbidden: the user's role does not allow the action.
        if (error.status === 403) {
          // Call error on notifier.
          notifier.error('You are not allowed to do that.');
          // Status 0 means the browser never got an answer (server down, offline).
        } else if (error.status === 0) {
          // Call error on notifier.
          notifier.error('The server could not be reached. Check your connection and try again.');
          // Server errors; 503 (Keycloak down) is left to the screen that knows its context.
        } else if (error.status >= 500 && error.status !== 503) {
          // Call error on notifier.
          notifier.error('Something went wrong on the server. Please try again.');
        }
      }
      // Always pass the error on, so the calling component can stop its loading spinner.
      return throwError(() => error);
    }),
  );
};
