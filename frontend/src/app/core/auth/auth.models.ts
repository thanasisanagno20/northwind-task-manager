/** Application role as the API names it (`Role` in the contract). */
// A "union type": a value of this type can only be one of these two exact strings.
export type Role = 'ASSIGNER' | 'ASSIGNEE';

/** What the UI needs to know about the signed-in user. */
export interface SessionUser {
  // Login name, e.g. "alice".
  readonly username: string;
  // Display name, e.g. "Alice Anderson".
  readonly fullName: string;
  // null when the token carries no role this application knows.
  readonly role: Role | null;
}

/** `initializing` until discovery finished; `unavailable` when Keycloak could not be reached. */
export type AuthStatus = 'initializing' | 'ready' | 'unavailable';
