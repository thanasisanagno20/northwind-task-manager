import { formatDate } from '@angular/common';
import { LOCALE_ID, Pipe, PipeTransform, inject } from '@angular/core';

/**
 * Formats a date-only `YYYY-MM-DD` value (e.g. "20 Dec 2026") in UTC so the calendar day never
 * shifts with the browser's time zone, which `new Date('2026-12-20')` + local formatting would do.
 */
@Pipe({ name: 'dueDate' })
export class DueDatePipe implements PipeTransform {
  private readonly locale = inject(LOCALE_ID);

  transform(value: string | null | undefined): string {
    if (!value || !/^\d{4}-\d{2}-\d{2}$/.test(value)) {
      return value ?? '';
    }
    return formatDate(`${value}T00:00:00Z`, 'd MMM y', this.locale, 'UTC');
  }
}
