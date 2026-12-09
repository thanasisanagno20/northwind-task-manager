import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/*
 * Client-side mirrors of the backend rules (api-contract: POST /api/tasks), for fast feedback
 * only. Lengths are counted in code points after trimming, as the backend does.
 */

/** Fails with `{ blank: true }` for strings that are empty after trimming. */
export const notBlank: ValidatorFn = (control: AbstractControl): ValidationErrors | null =>
  typeof control.value === 'string' && control.value.trim().length === 0 ? { blank: true } : null;

/**
 * Length of the trimmed text in Unicode code points, as the backend counts it: an emoji or other
 * character outside the Basic Multilingual Plane counts once, not as two UTF-16 units.
 */
export function trimmedLength(value: string): number {
  return [...value.trim()].length;
}

/** Fails with `{ maxlength: { requiredLength, actualLength } }` when the trimmed text is too long. */
export function maxTrimmedLength(max: number): ValidatorFn {
  return (control: AbstractControl): ValidationErrors | null => {
    const length = typeof control.value === 'string' ? trimmedLength(control.value) : 0;
    return length > max ? { maxlength: { requiredLength: max, actualLength: length } } : null;
  };
}

/**
 * Accepts a real calendar date `YYYY-MM-DD` with a four-digit year (the backend rejects years
 * after 9999). Empty values pass; combine with `Validators.required`.
 */
export const isoDate: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
  const value: unknown = control.value;
  if (typeof value !== 'string' || value === '') {
    return null;
  }
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value);
  if (!match) {
    return { isoDate: true };
  }
  const [year, month, day] = match.slice(1).map(Number);
  const date = new Date(Date.UTC(year, month - 1, day));
  const valid =
    date.getUTCFullYear() === year && date.getUTCMonth() === month - 1 && date.getUTCDate() === day;
  return valid ? null : { isoDate: true };
};

/** First applicable message for a control, or `null` when it is valid or untouched. */
export function controlError(control: AbstractControl, label: string): string | null {
  if (!control.errors || !(control.touched || control.dirty)) {
    return null;
  }
  const errors = control.errors;
  if (errors['server']) {
    return String(errors['server']);
  }
  if (errors['required'] || errors['blank']) {
    return `${label} is required.`;
  }
  if (errors['maxlength']) {
    const { requiredLength } = errors['maxlength'] as { requiredLength: number };
    return `${label} must be at most ${requiredLength} characters.`;
  }
  if (errors['isoDate']) {
    return `${label} must be a valid date.`;
  }
  return `${label} is invalid.`;
}
