// Angular's date formatting function (the same one the built-in date pipe uses).
import { formatDate } from '@angular/common';
// A pipe is a small template helper: {{ value | dueDate }}.
import { LOCALE_ID, Pipe, PipeTransform, inject } from '@angular/core';

/**
 * Formats a date-only `YYYY-MM-DD` value (e.g. "20 Dec 2026") in UTC so the calendar day never
 * shifts with the browser's time zone, which `new Date('2026-12-20')` + local formatting would do.
 */
// The name used in templates.
@Pipe({ name: 'dueDate' })
// Declares the class DueDatePipe.
export class DueDatePipe implements PipeTransform {
  // The user's language setting (default en-US), used for month names.
  private readonly locale = inject(LOCALE_ID);

  // Call transform.
  transform(value: string | null | undefined): string {
    // Not a YYYY-MM-DD date: show the text unchanged (or nothing for null/undefined) instead of failing.
    if (!value || !/^\d{4}-\d{2}-\d{2}$/.test(value)) {
      // Gives back value ?? ''.
      return value ?? '';
    }
    // Treat the date as midnight UTC and also FORMAT it in UTC, so the calendar day cannot shift.
    return formatDate(`${value}T00:00:00Z`, 'd MMM y', this.locale, 'UTC');
  }
}
