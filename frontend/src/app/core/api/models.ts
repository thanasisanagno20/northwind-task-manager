/**
 * Types mirroring `docs/api-contract.md` (v1). Ids of tasks, comments and history entries are
 * numbers; user ids are Keycloak `sub` UUID strings; dates are `YYYY-MM-DD`; timestamps are
 * ISO-8601 UTC instants.
 */
import { Role } from '../auth/auth.models';

export type { Role };

export interface UserRef {
  readonly id: string;
  readonly username: string;
  readonly fullName: string;
}

/** `GET /api/me`: the role here is authoritative for the UI. */
export interface CurrentUser extends UserRef {
  readonly role: Role;
}
