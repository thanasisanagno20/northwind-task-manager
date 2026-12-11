/** Application role as the API names it (`Role` in the contract). */
export type Role = 'ASSIGNER' | 'ASSIGNEE';

/** What the UI needs to know about the signed-in user. */
export interface SessionUser {
  readonly username: string;
  readonly fullName: string;
  readonly role: Role | null;
}

/** `initializing` until discovery finished; `unavailable` when Keycloak could not be reached. */
export type AuthStatus = 'initializing' | 'ready' | 'unavailable';
