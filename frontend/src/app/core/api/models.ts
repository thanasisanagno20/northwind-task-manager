/**
 * Types mirroring `docs/api-contract.md` (v1). Ids of tasks, comments and history entries are
 * numbers; user ids are Keycloak `sub` UUID strings; dates are `YYYY-MM-DD` strings (kept as
 * strings so no time-zone conversion can shift them); timestamps are ISO-8601 UTC instants.
 */
import { Role } from '../auth/auth.models';

// Re-export so API code can import Role from here too.
export type { Role };

// Allowed values, written as string literal types: TypeScript rejects anything else at compile time.
export type Priority = 'LOW' | 'MEDIUM' | 'HIGH';
// Declares the type TaskStatus.
export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'BLOCKED' | 'DONE';

// The same values as runtime lists (used to fill dropdowns). "readonly" prevents accidental changes.
export const PRIORITIES: readonly Priority[] = ['LOW', 'MEDIUM', 'HIGH'];
// Exports task statuses.
export const TASK_STATUSES: readonly TaskStatus[] = ['TODO', 'IN_PROGRESS', 'BLOCKED', 'DONE'];

// A user as the API shows them inside tasks and comments.
export interface UserRef {
  // Keycloak user id (a UUID in text form).
  readonly id: string;
  // Field username of type string.
  readonly username: string;
  // Field fullName of type string.
  readonly fullName: string;
}

/** `GET /api/me`: the role here is authoritative for the UI. */
export interface CurrentUser extends UserRef {
  // Which UI to show: ASSIGNER sees edit/delete/create, ASSIGNEE only status changes.
  readonly role: Role;
}

/** A row of `GET /api/tasks`. */
export interface TaskSummary {
  // Field id of type number.
  readonly id: number;
  // Field title of type string.
  readonly title: string;
  // Field status of type TaskStatus.
  readonly status: TaskStatus;
  // Field priority of type Priority.
  readonly priority: Priority;
  /** `YYYY-MM-DD` */
  readonly dueDate: string;
  /** Computed by the backend in the business time zone (FR-45). */
  readonly overdue: boolean;
  // Field assignee of type UserRef.
  readonly assignee: UserRef;
  // Field createdBy of type UserRef.
  readonly createdBy: UserRef;
  // ISO-8601 UTC timestamp, e.g. 2026-12-09T10:15:00Z.
  readonly createdAt: string;
  /** Optimistic-locking version; sent back on `PUT` and on `PATCH .../status`. */
  readonly version: number;
  /** Status targets the caller may choose next (FR-42). */
  readonly allowedTransitions: readonly TaskStatus[];
}

/** `GET /api/tasks/{id}` and the result of every write. */
export interface TaskDetails extends TaskSummary {
  // The description is optional, so it may be null.
  readonly description: string | null;
  // Field updatedAt of type string.
  readonly updatedAt: string;
}

// One line of a task's history; fromStatus is null for the first entry (creation).
export interface StatusHistoryEntry {
  // Field id of type number.
  readonly id: number;
  // Field fromStatus of type TaskStatus | null.
  readonly fromStatus: TaskStatus | null;
  // Field toStatus of type TaskStatus.
  readonly toStatus: TaskStatus;
  // Field changedBy of type UserRef.
  readonly changedBy: UserRef;
  // Field changedAt of type string.
  readonly changedAt: string;
}

// A comment on a task.
export interface TaskComment {
  // Field id of type number.
  readonly id: number;
  // Field author of type UserRef.
  readonly author: UserRef;
  // Field body of type string.
  readonly body: string;
  // Field createdAt of type string.
  readonly createdAt: string;
}

/** Query of `GET /api/tasks`; empty values are not sent. */
export interface TaskFilter {
  // "?" = optional: leave out (or null) to not filter by it.
  readonly status?: TaskStatus | null;
  // Field assigneeId of type string | null.
  readonly assigneeId?: string | null;
}

/** Body of `POST /api/tasks`. */
export interface CreateTaskRequest {
  // Field title of type string.
  readonly title: string;
  // Field description of type string | null.
  readonly description: string | null;
  // Field priority of type Priority.
  readonly priority: Priority;
  // Field dueDate of type string.
  readonly dueDate: string;
  // Field assigneeId of type string.
  readonly assigneeId: string;
}

/** Body of `PUT /api/tasks/{id}`. */
// Same fields as creating, plus the version the user edited (optimistic locking).
export interface UpdateTaskRequest extends CreateTaskRequest {
  // Field version of type number.
  readonly version: number;
}
