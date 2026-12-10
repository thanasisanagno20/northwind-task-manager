// signal: a reactive value, like the real AuthService uses.
import { signal } from '@angular/core';
// Our own code from ../app/core/api/models: TaskDetails, TaskSummary, UserRef.
import { TaskDetails, TaskSummary, UserRef } from '../app/core/api/models';
// Our own code from ../app/core/auth/auth.models: Role, SessionUser.
import { Role, SessionUser } from '../app/core/auth/auth.models';

// Three fixed demo people used by many tests (Alice is an assigner, Bob and Carol assignees).
// The ids are made-up UUIDs.
export const ALICE: UserRef = {
  id: 'a11ce000-0000-4000-8000-000000000001',
  username: 'alice',
  fullName: 'Alice Anderson',
};
export const BOB: UserRef = {
  id: 'b0b00000-0000-4000-8000-000000000002',
  username: 'bob',
  fullName: 'Bob Brown',
};
export const CAROL: UserRef = {
  id: 'ca201000-0000-4000-8000-000000000003',
  username: 'carol',
  fullName: 'Carol Clark',
};

// Builds a valid task summary; a test passes only the fields it cares about ("overrides" wins).
export function aTask(overrides: Partial<TaskSummary> = {}): TaskSummary {
  return {
    id: 1,
    title: 'Prepare sprint review deck',
    status: 'TODO',
    priority: 'MEDIUM',
    dueDate: '2026-12-20',
    overdue: false,
    assignee: BOB,
    createdBy: ALICE,
    createdAt: '2026-12-09T10:15:00Z',
    version: 3,
    allowedTransitions: ['IN_PROGRESS'],
    ...overrides,
  };
}

// Same for the detailed view: all summary fields plus description and update time.
export function aTaskDetails(overrides: Partial<TaskDetails> = {}): TaskDetails {
  return {
    ...aTask(),
    description: 'Slides for Friday.',
    updatedAt: '2026-12-09T10:15:00Z',
    ...overrides,
  };
}

/** Minimal `AuthService` stand-in whose role can be switched per test. */
export function fakeAuth(role: Role | null = 'ASSIGNER') {
  // The signed-in user: a fixed assignee (Bob) or assigner (Alice) depending on the role requested.
  const user = signal<SessionUser | null>(
    role === 'ASSIGNEE'
      ? { username: 'bob', fullName: 'Bob Brown', role }
      : { username: 'alice', fullName: 'Alice Anderson', role },
  );
  // Only what components use: the same members as the real AuthService, with vi.fn() spies for the
  // methods so tests can check they were called.
  return {
    user,
    role: () => user()?.role ?? null,
    isAssigner: () => user()?.role === 'ASSIGNER',
    loadCurrentUser: vi.fn(),
    login: vi.fn(),
    logout: vi.fn(),
  };
}
