// Angular core: Pipe, PipeTransform.
import { Pipe, PipeTransform } from '@angular/core';
// Our own code from ../../core/api/models: Priority, TaskStatus.
import { Priority, TaskStatus } from '../../core/api/models';

// Maps the API's status codes to friendly text. Record<K,V> forces an entry for every status.
export const STATUS_LABELS: Record<TaskStatus, string> = {
  // Property TODO: 'To do'.
  TODO: 'To do',
  IN_PROGRESS: 'In progress',
  BLOCKED: 'Blocked',
  DONE: 'Done',
};

// Same for priorities.
export const PRIORITY_LABELS: Record<Priority, string> = {
  // Property LOW: 'Low'.
  LOW: 'Low',
  MEDIUM: 'Medium',
  HIGH: 'High',
};

/** `IN_PROGRESS` → "In progress". */
@Pipe({ name: 'statusLabel' })
// Declares the class StatusLabelPipe.
export class StatusLabelPipe implements PipeTransform {
  // Call transform.
  transform(status: TaskStatus | null | undefined): string {
    // An em dash stands for "no value".
    return status ? STATUS_LABELS[status] : '—';
  }
}

/** `HIGH` → "High". */
@Pipe({ name: 'priorityLabel' })
// Declares the class PriorityLabelPipe.
export class PriorityLabelPipe implements PipeTransform {
  // Call transform.
  transform(priority: Priority | null | undefined): string {
    // Gives back priority ? PRIORITY_LABELS[priority] : '—'.
    return priority ? PRIORITY_LABELS[priority] : '—';
  }
}
