// input() declares a value the parent component passes in (a signal-based @Input).
import { ChangeDetectionStrategy, Component, input } from '@angular/core';
// Our own code from ../../core/api/models: Priority, TaskStatus.
import { Priority, TaskStatus } from '../../core/api/models';
// Our own code from ../pipes/labels.pipe: PriorityLabelPipe, StatusLabelPipe.
import { PriorityLabelPipe, StatusLabelPipe } from '../pipes/labels.pipe';

/*
 * Small text badges. Meaning is always carried by the text; colour is an extra cue only
 * (WCAG 1.4.1). Colours come from Material system tokens to keep contrast in the theme.
 */

// CSS shared by all three badges. :host means "the badge element itself".
const BADGE_STYLES = `
  :host {
    /* Shrink-wrapped box with centred content. */
    display: inline-flex;
    align-items: center;
    padding: 2px 8px;
    /* Huge radius = pill shape. */
    border-radius: 999px;
    font: var(--mat-sys-label-medium);
    /* Never wrap the text onto two lines. */
    white-space: nowrap;
    border: 1px solid transparent;
  }
`;

/** Task status as a labelled pill. */
@Component({
  // <app-status-badge [status]="task.status" />
  selector: 'app-status-badge',
  imports: [StatusLabelPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `{{ status() | statusLabel }}`,
  // Puts the status on the element as data-status="DONE", so the CSS below can colour by status.
  host: { '[attr.data-status]': 'status()' },
  styles: `
    ${BADGE_STYLES}
    :host {
      background: var(--mat-sys-surface-container-high);
      color: var(--mat-sys-on-surface);
      border-color: var(--mat-sys-outline-variant);
    }
    /* Colours differ per status; the text always says the status too (colour is only an extra cue). */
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
  // Required input: the parent must pass a status.
  readonly status = input.required<TaskStatus>();
}

/** Priority as text with a visual weight cue for HIGH. */
@Component({
  // <app-priority-badge [priority]="task.priority" />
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
    /* HIGH is bold with a red outline. */
    :host([data-priority='HIGH']) {
      font-weight: 700;
      border-color: var(--mat-sys-error);
      color: var(--mat-sys-error);
    }
  `,
})
export class PriorityBadge {
  // Required input: the priority to show.
  readonly priority = input.required<Priority>();
}

/** "Overdue" marker shown next to the due date when the API flags a task as overdue (FR-45). */
@Component({
  // <app-overdue-badge /> has no inputs: it is shown only when the task is overdue.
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
