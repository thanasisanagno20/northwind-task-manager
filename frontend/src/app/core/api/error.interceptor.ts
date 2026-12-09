import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { isApiUrl } from '../auth/auth.interceptor';
import { AuthService } from '../auth/auth.service';
import { Notifier } from '../notifications/notifier';

/**
 * Handles API failures that mean the same thing on every screen, so components only deal with
 * the cases they can act on (400 field errors, 404, 409, 503):
 *
 * - 401: the session is gone → start a new login.
 * - 403: the role does not allow it → "not allowed" message.
 * - network failure (status 0) and 5xx other than 503 → generic message.
 *
 * The error is always re-thrown so callers can stop spinners and restore state.
 */
export const errorInterceptor: HttpInterceptorFn = (request, next) => {
  if (!isApiUrl(request.url)) {
    return next(request);
  }
  const auth = inject(AuthService);
  const notifier = inject(Notifier);
  return next(request).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse) {
        if (error.status === 401) {
          auth.login();
        } else if (error.status === 403) {
          notifier.error('You are not allowed to do that.');
        } else if (error.status === 0) {
          notifier.error('The server could not be reached. Check your connection and try again.');
        } else if (error.status >= 500 && error.status !== 503) {
          notifier.error('Something went wrong on the server. Please try again.');
        }
      }
      return throwError(() => error);
    }),
  );
};
