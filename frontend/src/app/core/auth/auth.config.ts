import { AuthConfig } from 'angular-oauth2-oidc';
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
  return {
    issuer: settings.issuer,
    clientId: settings.clientId,
    responseType: 'code',
    scope: 'openid profile',
    redirectUri: `${origin}/`,
    postLogoutRedirectUri: `${origin}/`,
    // Keycloak runs on plain http://localhost in development; any remote issuer must use TLS.
    requireHttps: 'remoteOnly',
    // Refresh-token renewal: no silent-refresh iframe, so no third-party-cookie dependency
    // and no `frame-src` needed for renewal.
    useSilentRefresh: false,
    sessionChecksEnabled: false,
    clearHashAfterLogin: true,
    showDebugInformation: false,
  };
}
