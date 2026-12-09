/**
 * Runtime settings that differ between environments. The SPA is served at http://localhost:4200
 * both by `ng serve` and by nginx in Docker, and the browser reaches Keycloak at
 * http://localhost:8080 in both cases, so one file covers both today.
 */
export interface Environment {
  readonly auth: {
    /** Must equal the `iss` claim Keycloak puts into tokens (exact string match). */
    readonly issuer: string;
    /** Public client registered in the `northwind` realm. */
    readonly clientId: string;
  };
}

export const environment: Environment = {
  auth: {
    issuer: 'http://localhost:8080/realms/northwind',
    clientId: 'task-manager-frontend',
  },
};
