import { HttpErrorResponse } from '@angular/common/http';
import { AbstractControl } from '@angular/forms';

/** One field error inside a 400 `validation-error` problem. */
export interface FieldError {
  readonly field: string;
  readonly message: string;
}

/** RFC 9457 problem as the backend sends it (`application/problem+json`). */
export interface ProblemDetail {
  readonly type?: string;
  readonly title?: string;
  /** HTTP status; `0` means the request never reached the server. */
  readonly status: number;
  readonly detail?: string;
  readonly instance?: string;
  readonly errors?: readonly FieldError[];
}

/** Last path segment of the problem `type` URI, e.g. `concurrent-modification`. */
export type ProblemKind =
  | 'validation-error'
  | 'unauthenticated'
  | 'forbidden'
  | 'not-found'
  | 'invalid-status-transition'
  | 'concurrent-modification'
  | 'keycloak-unavailable'
  | 'internal-error';

/** Shown when a status change used a version that someone else has already moved on from. */
export const STATUS_CONFLICT_MESSAGE = 'Someone else changed this task. The list was reloaded.';

const GENERIC_MESSAGE = 'Something went wrong. Please try again.';

/**
 * Normalises any HTTP failure into a `ProblemDetail`. Non-problem bodies (HTML error pages from a
 * proxy, plain text) are dropped so raw server output never reaches the user.
 */
export function toProblem(error: unknown): ProblemDetail {
  if (error instanceof HttpErrorResponse) {
    const body: unknown = error.error;
    if (isProblemBody(body)) {
      return { ...body, status: typeof body.status === 'number' ? body.status : error.status };
    }
    return { status: error.status };
  }
  return { status: -1 };
}

function isProblemBody(body: unknown): body is Partial<ProblemDetail> {
  return (
    typeof body === 'object' &&
    body !== null &&
    ('type' in body || 'title' in body || 'detail' in body || 'errors' in body)
  );
}

/** True if the problem `type` URI ends with the given kind (type URIs are identifiers only). */
export function isProblemKind(problem: ProblemDetail, kind: ProblemKind): boolean {
  return problem.type?.endsWith(`/${kind}`) ?? false;
}

/**
 * A sentence safe to show to users. Uses the server's `detail` for client errors (4xx), which the
 * backend writes for humans (e.g. which status transitions are allowed); 5xx and unknown failures
 * get a generic message because their details belong in the server log.
 */
export function problemMessage(problem: ProblemDetail, fallback = GENERIC_MESSAGE): string {
  if (problem.status >= 400 && problem.status < 500) {
    return problem.detail ?? problem.title ?? fallback;
  }
  return fallback;
}

/**
 * Puts the field errors of a 400 problem onto the matching form controls as `{ server: message }`
 * and marks them touched so the messages show inline (NFR-12).
 *
 * @returns messages for fields that have no control in the form, to show as a general error
 */
export function applyProblemToForm(form: AbstractControl, problem: ProblemDetail): string[] {
  const unmatched: string[] = [];
  for (const { field, message } of problem.errors ?? []) {
    const control = field ? form.get(field) : null;
    if (control) {
      control.setErrors({ ...(control.errors ?? {}), server: message });
      control.markAsTouched();
    } else {
      unmatched.push(field ? `${field}: ${message}` : message);
    }
  }
  return unmatched;
}
