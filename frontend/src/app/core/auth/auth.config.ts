// The library's configuration type.
import { AuthConfig } from 'angular-oauth2-oidc';
// Our own code from ../../../environments/environment: Environment.
import { Environment } from '../../../environments/environment';

/**
 * Builds the OIDC client configuration: Authorization Code flow with PKCE (S256, the library
 * default for `responseType: 'code'`) against a public client, renewing tokens with the refresh
 * token instead of a hidden iframe (ADR-004, ADR-015, SEC-07).
 *
 * @param settings issuer and client id from the environment file
 * @param origin the SPA origin; the redirect URIs must match the realm client exactly
 *   (`http://localhost:4200/`)
 */
export function buildAuthConfig(settings: Environment['auth'], origin: string): AuthConfig {
  // Gives back {.
  return {
    // Keycloak realm URL; the library downloads its discovery document from here.
    issuer: settings.issuer,
    // Which Keycloak client we are.
    clientId: settings.clientId,
    // 'code' = Authorization Code flow (the secure modern choice for browser apps, with PKCE).
    responseType: 'code',
    // openid is required for OIDC; profile adds name and username to the ID token.
    scope: 'openid profile',
    // Where Keycloak sends the browser back after login. Must match the realm's registered redirect URI exactly.
    redirectUri: `${origin}/`,
    // Where Keycloak sends the browser back after logout.
    postLogoutRedirectUri: `${origin}/`,
    // Keycloak runs on plain http://localhost in development; any remote issuer must use TLS.
    requireHttps: 'remoteOnly',
    // Refresh-token renewal: no silent-refresh iframe, so no third-party-cookie dependency
    // and no `frame-src` needed for renewal.
    useSilentRefresh: false,
    // The old "session check" iframe is not used either.
    sessionChecksEnabled: false,
    // Remove the #... part of the URL after login so tokens/state do not linger in the address bar.
    clearHashAfterLogin: true,
    // No verbose logging of tokens in the console.
    showDebugInformation: false,
  };
}
