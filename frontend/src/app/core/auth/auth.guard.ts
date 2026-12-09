import { inject } from '@angular/core';
import { CanActivateFn } from '@angular/router';
import { AuthService } from './auth.service';

/**
 * Lets the route activate only with a valid (or refreshable) access token; otherwise starts the
 * Keycloak login (FR-01). When Keycloak is unreachable it blocks without redirecting, so the shell
 * can show an error instead of looping.
 */
export const authGuard: CanActivateFn = async () => {
  const auth = inject(AuthService);
  if (auth.status() === 'unavailable') {
    return false;
  }
  if (await auth.ensureAuthenticated()) {
    return true;
  }
  auth.login();
  return false;
};
