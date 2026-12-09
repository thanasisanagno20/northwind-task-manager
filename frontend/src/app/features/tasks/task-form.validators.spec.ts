import { FormControl } from '@angular/forms';
import {
  controlError,
  isoDate,
  maxTrimmedLength,
  notBlank,
  trimmedLength,
} from './task-form.validators';

describe('task form validators', () => {
  it('notBlank rejects whitespace-only text', () => {
    expect(notBlank(new FormControl('  \t '))).toEqual({ blank: true });
    expect(notBlank(new FormControl(' a '))).toBeNull();
  });

  it('maxTrimmedLength counts characters after trimming', () => {
    const max3 = maxTrimmedLength(3);
    expect(max3(new FormControl('  abc  '))).toBeNull();
    expect(max3(new FormControl('abcd'))).toEqual({
      maxlength: { requiredLength: 3, actualLength: 4 },
    });
  });

  it('counts Unicode code points, not UTF-16 units', () => {
    const emoji = '\u{1F600}'; // one code point, two UTF-16 units
    expect(emoji.length).toBe(2);
    expect(trimmedLength(` ${emoji.repeat(3)} `)).toBe(3);
    expect(maxTrimmedLength(3)(new FormControl(emoji.repeat(3)))).toBeNull();
    expect(maxTrimmedLength(3)(new FormControl(emoji.repeat(4)))).toEqual({
      maxlength: { requiredLength: 3, actualLength: 4 },
    });
  });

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
      expect(controlError(control, 'Title')).toBeNull();
      control.markAsTouched();
      expect(controlError(control, 'Title')).toBe('Title is required.');
    });

    it('prefers the server message', () => {
      const control = new FormControl('x');
      control.setErrors({ server: 'must be a user with the assignee role', required: true });
      control.markAsTouched();
      expect(controlError(control, 'Assignee')).toBe('must be a user with the assignee role');
    });

    it('describes length limits', () => {
      const control = new FormControl('abcd', { validators: maxTrimmedLength(3) });
      control.markAsDirty();
      expect(controlError(control, 'Title')).toBe('Title must be at most 3 characters.');
    });
  });
});
