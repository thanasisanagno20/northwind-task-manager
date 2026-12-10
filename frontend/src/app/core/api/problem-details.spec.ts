// Angular HTTP client and interceptors: HttpErrorResponse.
import { HttpErrorResponse } from '@angular/common/http';
// Angular reactive forms: FormControl, FormGroup.
import { FormControl, FormGroup } from '@angular/forms';
// Our own code from ./problem-details: ProblemDetail, applyProblemToForm, isProblemKind, problemMessage, toProblem.
import {
  // Item: ProblemDetail.
  ProblemDetail,
  applyProblemToForm,
  isProblemKind,
  problemMessage,
  toProblem,
} from './problem-details';

// Test group: problem details.
describe('problem details', () => {
  // A sample 400 response shaped like the backend's validation errors (RFC 9457 problem details).
  const validation: ProblemDetail = {
    // Property type: 'https://northwind.example/problems/validation-er....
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
      // Local value error: new HttpErrorResponse({ status: 400, error: validation })
      const error = new HttpErrorResponse({ status: 400, error: validation });
      // Checks that toProblem(error) equals validation.
      expect(toProblem(error)).toEqual(validation);
    });

    // Test: drops non-problem bodies such as proxy HTML pages.
    it('drops non-problem bodies such as proxy HTML pages', () => {
      // A reverse proxy answered with an HTML page: only the status code is kept.
      const error = new HttpErrorResponse({ status: 502, error: '<html>Bad gateway</html>' });
      // Checks that toProblem(error) equals { status: 502 }.
      expect(toProblem(error)).toEqual({ status: 502 });
    });

    // Test: reports network failures as status 0.
    it('reports network failures as status 0', () => {
      // Local value error: new HttpErrorResponse({ status: 0, error: new ProgressEvent...
      const error = new HttpErrorResponse({ status: 0, error: new ProgressEvent('error') });
      // Checks that toProblem(error).status is 0.
      expect(toProblem(error).status).toBe(0);
    });
  });

  // Test: matches problem kinds by the type suffix.
  it('matches problem kinds by the type suffix', () => {
    // Checks that isProblemKind(validation, 'validation-e... is true.
    expect(isProblemKind(validation, 'validation-error')).toBe(true);
    // Checks that isProblemKind(validation, 'not-found') is false.
    expect(isProblemKind(validation, 'not-found')).toBe(false);
    // A problem without a type never matches.
    expect(isProblemKind({ status: 409 }, 'concurrent-modification')).toBe(false);
  });

  // Test: uses detail for client errors and a generic text for server errors.
  it('uses detail for client errors and a generic text for server errors', () => {
    // Call expect.
    expect(problemMessage({ status: 409, detail: 'Allowed: DONE, BLOCKED' })).toBe(
      'Allowed: DONE, BLOCKED',
    );
    // A 5xx detail may leak internals, so it is replaced by a generic text.
    expect(problemMessage({ status: 500, detail: 'NullPointerException at …' })).toBe(
      'Something went wrong. Please try again.',
    );
  });

  describe('applyProblemToForm', () => {
    // Test: sets server errors on matching controls and returns the rest.
    it('sets server errors on matching controls and returns the rest', () => {
      // A small form with two fields the server complains about and one it does not.
      const form = new FormGroup({
        // Property title: new FormControl('x').
        title: new FormControl('x'),
        assigneeId: new FormControl('u-1'),
        priority: new FormControl('LOW'),
      });

      const unmatched = applyProblemToForm(form, validation);

      // Checks that form.controls.title.errors equals { server: 'must not be blank' }.
      expect(form.controls.title.errors).toEqual({ server: 'must not be blank' });
      // Touched, so the message is displayed.
      expect(form.controls.title.touched).toBe(true);
      // Call expect.
      expect(form.controls.assigneeId.getError('server')).toBe(
        'must be a user with the assignee role',
      );
      // A field the server did not mention stays clean.
      expect(form.controls.priority.errors).toBeNull();
      // The unknown field comes back as text for a general message.
      expect(unmatched).toEqual(['unknownField: is odd']);
    });

    // Test: does nothing without field errors.
    it('does nothing without field errors', () => {
      // Local value form: new FormGroup({ title: new FormControl('x') })
      const form = new FormGroup({ title: new FormControl('x') });
      // Checks that applyProblemToForm(form, { status: 409 ... equals [].
      expect(applyProblemToForm(form, { status: 409 })).toEqual([]);
      // Checks that form.valid is true.
      expect(form.valid).toBe(true);
    });
  });
});
