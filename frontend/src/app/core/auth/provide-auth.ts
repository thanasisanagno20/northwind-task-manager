// Angular core: EnvironmentProviders, inject, makeEnvironmentProviders, provideAppInitializer.
import {
  // Item: EnvironmentProviders.
  EnvironmentProviders,
  inject,
  makeEnvironmentProviders,
  provideAppInitializer,
} from '@angular/core';
// OAuthStorage: where the library keeps tokens. provideOAuthClient: registers the library's services.
import { OAuthStorage, provideOAuthClient } from 'angular-oauth2-oidc';
// Our own code from ./auth.service: AuthService.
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
  // Bundles several providers into one so app.config.ts can list them as a single line.
  return makeEnvironmentProviders([
    // Registers the library; the option stops it from adding tokens to requests by itself.
    provideOAuthClient({ resourceServer: { sendAccessToken: false } }),
    // Tokens go to sessionStorage: they disappear when the tab is closed (safer than localStorage).
    { provide: OAuthStorage, useFactory: () => sessionStorage },
    // Runs AuthService.init() before the app shows anything; Angular waits for it to finish.
    provideAppInitializer(() => inject(AuthService).init()),
  ]);
}
