// FormControl: a single form field, the thing validators look at.
import { FormControl } from '@angular/forms';
// Our own code from ./task-form.validators: controlError, isoDate, maxTrimmedLength, notBlank, trimmedLength.
import {
  controlError,
  isoDate,
  maxTrimmedLength,
  notBlank,
  trimmedLength,
} from './task-form.validators';

describe('task form validators', () => {
  it('notBlank rejects whitespace-only text', () => {
    // Only spaces and a tab: invalid.
    expect(notBlank(new FormControl('  \t '))).toEqual({ blank: true });
    // Text with surrounding spaces: valid (null means "no error").
    expect(notBlank(new FormControl(' a '))).toBeNull();
  });

  it('maxTrimmedLength counts characters after trimming', () => {
    const max3 = maxTrimmedLength(3);
    // Spaces around the text do not count.
    expect(max3(new FormControl('  abc  '))).toBeNull();
    expect(max3(new FormControl('abcd'))).toEqual({
      maxlength: { requiredLength: 3, actualLength: 4 },
    });
  });

  it('counts Unicode code points, not UTF-16 units', () => {
    const emoji = '\u{1F600}'; // one code point, two UTF-16 units
    // JavaScript's own length would count 2: this proves why we count code points.
    expect(emoji.length).toBe(2);
    // Three emojis = length 3, even with spaces around.
    expect(trimmedLength(` ${emoji.repeat(3)} `)).toBe(3);
    // Exactly at the limit: valid. One more: invalid.
    expect(maxTrimmedLength(3)(new FormControl(emoji.repeat(3)))).toBeNull();
    expect(maxTrimmedLength(3)(new FormControl(emoji.repeat(4)))).toEqual({
      maxlength: { requiredLength: 3, actualLength: 4 },
    });
  });

  // A table of inputs and expected results: valid dates, a leap day, empty (left to "required"),
  // and invalid ones (no Feb 29 in 2026, month 13, wrong format, five-digit year).
  it.each([
    ['2026-12-20', null],
    ['2028-02-29', null],
    ['', null],
    ['2026-02-29', { isoDate: true }],
    ['2026-13-01', { isoDate: true }],
    ['20-12-2026', { isoDate: true }],
    ['10000-01-01', { isoDate: true }],
  ])('isoDate(%s)', (value, expected) => {
    expect(isoDate(new FormControl(value))).toEqual(expected);
  });

  describe('controlError', () => {
    it('stays quiet until the control was touched', () => {
      const control = new FormControl('', { validators: notBlank });
      // Untouched: no message yet, even though it is invalid.
      expect(controlError(control, 'Title')).toBeNull();
      control.markAsTouched();
      expect(controlError(control, 'Title')).toBe('Title is required.');
    });

    it('prefers the server message', () => {
      const control = new FormControl('x');
      // A server message and a client error at the same time: the server's wins.
      control.setErrors({ server: 'must be a user with the assignee role', required: true });
      control.markAsTouched();
      expect(controlError(control, 'Assignee')).toBe('must be a user with the assignee role');
    });

    it('describes length limits', () => {
      const control = new FormControl('abcd', { validators: maxTrimmedLength(3) });
      // Dirty (edited) counts like touched.
      control.markAsDirty();
      expect(controlError(control, 'Title')).toBe('Title must be at most 3 characters.');
    });
  });
});
