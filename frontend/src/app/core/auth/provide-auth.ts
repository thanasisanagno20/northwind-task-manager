import {
  EnvironmentProviders,
  inject,
  makeEnvironmentProviders,
  provideAppInitializer,
} from '@angular/core';
import { OAuthStorage, provideOAuthClient } from 'angular-oauth2-oidc';
import { AuthService } from './auth.service';

/**
 * Registers the OIDC client and completes any pending login before the router's first navigation.
 *
 * - Tokens live in `sessionStorage` (cleared when the tab closes), never `localStorage` (ADR-017).
 * - `sendAccessToken: false`: the library must not attach tokens; `authInterceptor` does that for
 *   `/api` only. (Its class-based interceptor is also inert because the app does not use
 *   `withInterceptorsFromDi()`.)
 */
export function provideAuth(): EnvironmentProviders {
  return makeEnvironmentProviders([
    provideOAuthClient({ resourceServer: { sendAccessToken: false } }),
    { provide: OAuthStorage, useFactory: () => sessionStorage },
    provideAppInitializer(() => inject(AuthService).init()),
  ]);
}
