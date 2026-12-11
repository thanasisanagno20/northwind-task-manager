/**
 * Runtime settings that differ between environments. The SPA is served at http://localhost:4200
 * both by `ng serve` and by nginx in Docker, and the browser reaches Keycloak at
 * http://localhost:8080 in both cases, so one file covers both today.
 */
// The shape of the settings object (TypeScript checks every use against it).
export interface Environment {
  // "readonly" means these values cannot be reassigned after creation.
  readonly auth: {
    /** Must equal the `iss` claim Keycloak puts into tokens (exact string match). */
    readonly issuer: string;
    /** Public client registered in the `northwind` realm. */
    readonly clientId: string;
  };
}

// The values used at runtime. Both ng serve and the Docker image use these, because the URLs are the same.
export const environment: Environment = {
  // Property auth: {.
  auth: {
    // Property issuer: 'http://localhost:8080/realms/northwind'.
    issuer: 'http://localhost:8080/realms/northwind',
    // Name of the browser app inside Keycloak (a "public" client: it has no secret, it uses PKCE instead).
    clientId: 'task-manager-frontend',
  },
};
