// Angular core: inject.
import { inject } from '@angular/core';
// The type of a route guard written as a function.
import { CanActivateFn } from '@angular/router';
// Our own code from ./auth.service: AuthService.
import { AuthService } from './auth.service';

/**
 * Lets the route activate only with a valid (or refreshable) access token; otherwise starts the
 * Keycloak login (FR-01). When Keycloak is unreachable it blocks without redirecting, so the shell
 * can show an error instead of looping.
 */
export const authGuard: CanActivateFn = async () => {
  // Local value auth: inject(AuthService)
  const auth = inject(AuthService);
  // Keycloak cannot be reached: do not redirect (that would loop), just refuse; the App shell shows a message.
  if (auth.status() === 'unavailable') {
    // Gives back false.
    return false;
  }
  // Logged in, or a renewal with the refresh token worked: allow the page.
  if (await auth.ensureAuthenticated()) {
    // Gives back true.
    return true;
  }
  // Not logged in: send the browser to Keycloak and block this navigation.
  auth.login();
  // Gives back false.
  return false;
};
