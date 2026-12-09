// A validator is a function that looks at a form control and returns an error object, or null when valid.
import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/*
 * Client-side mirrors of the backend rules (api-contract: POST /api/tasks), for fast feedback
 * only. Lengths are counted in code points after trimming, as the backend does.
 */

/** Fails with `{ blank: true }` for strings that are empty after trimming. */
export const notBlank: ValidatorFn = (control: AbstractControl): ValidationErrors | null =>
  // Only strings are checked; other values (null) are left to the "required" validator.
  typeof control.value === 'string' && control.value.trim().length === 0 ? { blank: true } : null;

/**
 * Length of the trimmed text in Unicode code points, as the backend counts it: an emoji or other
 * character outside the Basic Multilingual Plane counts once, not as two UTF-16 units.
 */
export function trimmedLength(value: string): number {
  // Spreading a string iterates by code point (not by UTF-16 unit), so an emoji counts as 1.
  return [...value.trim()].length;
}

/** Fails with `{ maxlength: { requiredLength, actualLength } }` when the trimmed text is too long. */
export function maxTrimmedLength(max: number): ValidatorFn {
  // A function that returns a validator, so the limit can be a parameter.
  return (control: AbstractControl): ValidationErrors | null => {
    const length = typeof control.value === 'string' ? trimmedLength(control.value) : 0;
    // The error shape matches Angular's built-in maxlength validator, so controlError() can handle it.
    return length > max ? { maxlength: { requiredLength: max, actualLength: length } } : null;
  };
}

/**
 * Accepts a real calendar date `YYYY-MM-DD` with a four-digit year (the backend rejects years
 * after 9999). Empty values pass; combine with `Validators.required`.
 */
export const isoDate: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
  const value: unknown = control.value;
  // Empty is allowed here; "required" reports it separately.
  if (typeof value !== 'string' || value === '') {
    return null;
  }
  // Four-digit year, two-digit month and day.
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value);
  if (!match) {
    return { isoDate: true };
  }
  const [year, month, day] = match.slice(1).map(Number);
  // Build the date and compare it back: JavaScript silently rolls 2026-02-31 over to March 3,
  // so a mismatch means the day did not really exist.
  const date = new Date(Date.UTC(year, month - 1, day));
  const valid =
    date.getUTCFullYear() === year && date.getUTCMonth() === month - 1 && date.getUTCDate() === day;
  return valid ? null : { isoDate: true };
};

/** First applicable message for a control, or `null` when it is valid or untouched. */
export function controlError(control: AbstractControl, label: string): string | null {
  // Show nothing for a valid control, or one the user has not interacted with yet.
  if (!control.errors || !(control.touched || control.dirty)) {
    return null;
  }
  const errors = control.errors;
  // A message sent by the backend wins.
  if (errors['server']) {
    return String(errors['server']);
  }
  // Empty (or only spaces).
  if (errors['required'] || errors['blank']) {
    return `${label} is required.`;
  }
  // Too long.
  if (errors['maxlength']) {
    const { requiredLength } = errors['maxlength'] as { requiredLength: number };
    return `${label} must be at most ${requiredLength} characters.`;
  }
  // Not a real date.
  if (errors['isoDate']) {
    return `${label} must be a valid date.`;
  }
  // Any other error.
  return `${label} is invalid.`;
}
