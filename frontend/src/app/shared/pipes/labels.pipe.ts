import { Pipe, PipeTransform } from '@angular/core';
import { Priority, TaskStatus } from '../../core/api/models';

export const STATUS_LABELS: Record<TaskStatus, string> = {
  TODO: 'To do',
  IN_PROGRESS: 'In progress',
  BLOCKED: 'Blocked',
  DONE: 'Done',
};

export const PRIORITY_LABELS: Record<Priority, string> = {
  LOW: 'Low',
  MEDIUM: 'Medium',
  HIGH: 'High',
};

/** `IN_PROGRESS` → "In progress". */
@Pipe({ name: 'statusLabel' })
export class StatusLabelPipe implements PipeTransform {
  transform(status: TaskStatus | null | undefined): string {
    return status ? STATUS_LABELS[status] : '—';
  }
}

/** `HIGH` → "High". */
@Pipe({ name: 'priorityLabel' })
export class PriorityLabelPipe implements PipeTransform {
  transform(priority: Priority | null | undefined): string {
    return priority ? PRIORITY_LABELS[priority] : '—';
  }
}
