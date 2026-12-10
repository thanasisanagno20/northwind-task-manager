// The error object Angular's HttpClient produces for failed requests.
import { HttpErrorResponse } from '@angular/common/http';
// Base type of form controls and groups.
import { AbstractControl } from '@angular/forms';

/** One field error inside a 400 `validation-error` problem. */
export interface FieldError {
  // Field field of type string.
  readonly field: string;
  // Field message of type string.
  readonly message: string;
}

/** RFC 9457 problem as the backend sends it (`application/problem+json`). */
export interface ProblemDetail {
  // Field type of type string.
  readonly type?: string;
  // Field title of type string.
  readonly title?: string;
  /** HTTP status; `0` means the request never reached the server. */
  readonly status: number;
  // Field detail of type string.
  readonly detail?: string;
  // Field instance of type string.
  readonly instance?: string;
  // Field errors of type readonly FieldError[].
  readonly errors?: readonly FieldError[];
}

/** Last path segment of the problem `type` URI, e.g. `concurrent-modification`. */
// The error kinds the backend can send (see ProblemType in the backend).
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

// Used when there is nothing better (and for server errors, whose details must not be shown to users).
const GENERIC_MESSAGE = 'Something went wrong. Please try again.';

/**
 * Normalises any HTTP failure into a `ProblemDetail`. Non-problem bodies (HTML error pages from a
 * proxy, plain text) are dropped so raw server output never reaches the user.
 */
export function toProblem(error: unknown): ProblemDetail {
  // Condition: error instanceof HttpErrorResponse.
  if (error instanceof HttpErrorResponse) {
    // Local value body: unknown: error.error
    const body: unknown = error.error;
    // The server sent a proper problem body: use it, making sure "status" is a number.
    if (isProblemBody(body)) {
      // Gives back { ...body, status: typeof body.status === 'number' ? b....
      return { ...body, status: typeof body.status === 'number' ? body.status : error.status };
    }
    // Anything else (HTML from a proxy, empty body): keep only the status code.
    return { status: error.status };
  }
  // Not an HTTP error at all (a programming error): -1 marks "unknown".
  return { status: -1 };
}

// Type guard: after this check TypeScript treats the value as a problem body. Looks for problem-like keys.
function isProblemBody(body: unknown): body is Partial<ProblemDetail> {
  // Gives back (.
  return (
    typeof body === 'object' &&
    body !== null &&
    ('type' in body || 'title' in body || 'detail' in body || 'errors' in body)
  );
}

/** True if the problem `type` URI ends with the given kind (type URIs are identifiers only). */
export function isProblemKind(problem: ProblemDetail, kind: ProblemKind): boolean {
  // "?." safely handles a missing type; "?? false" turns undefined into false.
  return problem.type?.endsWith(`/${kind}`) ?? false;
}

/**
 * A sentence safe to show to users. Uses the server's `detail` for client errors (4xx), which the
 * backend writes for humans (e.g. which status transitions are allowed); 5xx and unknown failures
 * get a generic message because their details belong in the server log.
 */
export function problemMessage(problem: ProblemDetail, fallback = GENERIC_MESSAGE): string {
  // Client errors (4xx) carry messages written for humans.
  if (problem.status >= 400 && problem.status < 500) {
    // Gives back problem.detail ?? problem.title ?? fallback.
    return problem.detail ?? problem.title ?? fallback;
  }
  // Server errors and unknown failures: never show internals.
  return fallback;
}

/**
 * Puts the field errors of a 400 problem onto the matching form controls as `{ server: message }`
 * and marks them touched so the messages show inline (NFR-12).
 *
 * @returns messages for fields that have no control in the form, to show as a general error
 */
export function applyProblemToForm(form: AbstractControl, problem: ProblemDetail): string[] {
  // Messages for fields that do not exist in the form.
  const unmatched: string[] = [];
  // Loop: const { field, message } of problem.errors ?? [].
  for (const { field, message } of problem.errors ?? []) {
    // Find the form control with the same name as the field the server complained about.
    const control = field ? form.get(field) : null;
    // Condition: control.
    if (control) {
      // Add a "server" error next to any existing ones, so the template can show the message.
      control.setErrors({ ...(control.errors ?? {}), server: message });
      // Touched controls display their errors.
      control.markAsTouched();
      // Otherwise:
    } else {
      // Call push on unmatched.
      unmatched.push(field ? `${field}: ${message}` : message);
    }
  }
  // Gives back unmatched.
  return unmatched;
}
