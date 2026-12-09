import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { Priority, TaskStatus } from '../../core/api/models';
import { PriorityLabelPipe, StatusLabelPipe } from '../pipes/labels.pipe';

/*
 * Small text badges. Meaning is always carried by the text; colour is an extra cue only
 * (WCAG 1.4.1). Colours come from Material system tokens to keep contrast in the theme.
 */

const BADGE_STYLES = `
  :host {
    display: inline-flex;
    align-items: center;
    padding: 2px 8px;
    border-radius: 999px;
    font: var(--mat-sys-label-medium);
    white-space: nowrap;
    border: 1px solid transparent;
  }
`;

/** Task status as a labelled pill. */
@Component({
  selector: 'app-status-badge',
  imports: [StatusLabelPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `{{ status() | statusLabel }}`,
  host: { '[attr.data-status]': 'status()' },
  styles: `
    ${BADGE_STYLES}
    :host {
      background: var(--mat-sys-surface-container-high);
      color: var(--mat-sys-on-surface);
      border-color: var(--mat-sys-outline-variant);
    }
    :host([data-status='IN_PROGRESS']) {
      background: var(--mat-sys-primary-container);
      color: var(--mat-sys-on-primary-container);
    }
    :host([data-status='BLOCKED']) {
      background: var(--mat-sys-tertiary-container);
      color: var(--mat-sys-on-tertiary-container);
    }
    :host([data-status='DONE']) {
      background: var(--mat-sys-secondary-container);
      color: var(--mat-sys-on-secondary-container);
    }
  `,
})
export class StatusBadge {
  readonly status = input.required<TaskStatus>();
}

/** Priority as text with a visual weight cue for HIGH. */
@Component({
  selector: 'app-priority-badge',
  imports: [PriorityLabelPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `{{ priority() | priorityLabel }}`,
  host: { '[attr.data-priority]': 'priority()' },
  styles: `
    ${BADGE_STYLES}
    :host {
      border-color: var(--mat-sys-outline-variant);
    }
    :host([data-priority='HIGH']) {
      font-weight: 700;
      border-color: var(--mat-sys-error);
      color: var(--mat-sys-error);
    }
  `,
})
export class PriorityBadge {
  readonly priority = input.required<Priority>();
}

/** "Overdue" marker shown next to the due date when the API flags a task as overdue (FR-45). */
@Component({
  selector: 'app-overdue-badge',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `Overdue`,
  styles: `
    ${BADGE_STYLES}
    :host {
      background: var(--mat-sys-error-container);
      color: var(--mat-sys-on-error-container);
      font-weight: 700;
    }
  `,
})
export class OverdueBadge {}
