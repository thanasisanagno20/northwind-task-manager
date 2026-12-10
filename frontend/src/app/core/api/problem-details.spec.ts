// Angular HTTP client and interceptors: HttpErrorResponse.
import { HttpErrorResponse } from '@angular/common/http';
// Angular reactive forms: FormControl, FormGroup.
import { FormControl, FormGroup } from '@angular/forms';
// Our own code from ./problem-details: ProblemDetail, applyProblemToForm, isProblemKind, problemMessage, toProblem.
import {
  ProblemDetail,
  applyProblemToForm,
  isProblemKind,
  problemMessage,
  toProblem,
} from './problem-details';

describe('problem details', () => {
  // A sample 400 response shaped like the backend's validation errors (RFC 9457 problem details).
  const validation: ProblemDetail = {
    type: 'https://northwind.example/problems/validation-error',
    title: 'Validation failed',
    status: 400,
    detail: 'The request contains invalid fields.',
    errors: [
      { field: 'title', message: 'must not be blank' },
      { field: 'assigneeId', message: 'must be a user with the assignee role' },
      // A field the form does not have: must be reported back as "unmatched".
      { field: 'unknownField', message: 'is odd' },
    ],
  };

  describe('toProblem', () => {
    // A proper problem body is passed through unchanged.
    it('reads an RFC 9457 body', () => {
      const error = new HttpErrorResponse({ status: 400, error: validation });
      expect(toProblem(error)).toEqual(validation);
    });

    it('drops non-problem bodies such as proxy HTML pages', () => {
      // A reverse proxy answered with an HTML page: only the status code is kept.
      const error = new HttpErrorResponse({ status: 502, error: '<html>Bad gateway</html>' });
      expect(toProblem(error)).toEqual({ status: 502 });
    });

    it('reports network failures as status 0', () => {
      const error = new HttpErrorResponse({ status: 0, error: new ProgressEvent('error') });
      expect(toProblem(error).status).toBe(0);
    });
  });

  it('matches problem kinds by the type suffix', () => {
    expect(isProblemKind(validation, 'validation-error')).toBe(true);
    expect(isProblemKind(validation, 'not-found')).toBe(false);
    // A problem without a type never matches.
    expect(isProblemKind({ status: 409 }, 'concurrent-modification')).toBe(false);
  });

  it('uses detail for client errors and a generic text for server errors', () => {
    expect(problemMessage({ status: 409, detail: 'Allowed: DONE, BLOCKED' })).toBe(
      'Allowed: DONE, BLOCKED',
    );
    // A 5xx detail may leak internals, so it is replaced by a generic text.
    expect(problemMessage({ status: 500, detail: 'NullPointerException at …' })).toBe(
      'Something went wrong. Please try again.',
    );
  });

  describe('applyProblemToForm', () => {
    it('sets server errors on matching controls and returns the rest', () => {
      // A small form with two fields the server complains about and one it does not.
      const form = new FormGroup({
        title: new FormControl('x'),
        assigneeId: new FormControl('u-1'),
        priority: new FormControl('LOW'),
      });

      const unmatched = applyProblemToForm(form, validation);

      expect(form.controls.title.errors).toEqual({ server: 'must not be blank' });
      // Touched, so the message is displayed.
      expect(form.controls.title.touched).toBe(true);
      expect(form.controls.assigneeId.getError('server')).toBe(
        'must be a user with the assignee role',
      );
      // A field the server did not mention stays clean.
      expect(form.controls.priority.errors).toBeNull();
      // The unknown field comes back as text for a general message.
      expect(unmatched).toEqual(['unknownField: is odd']);
    });

    it('does nothing without field errors', () => {
      const form = new FormGroup({ title: new FormControl('x') });
      expect(applyProblemToForm(form, { status: 409 })).toEqual([]);
      expect(form.valid).toBe(true);
    });
  });
});
