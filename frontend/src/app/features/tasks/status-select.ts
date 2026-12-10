// Angular core: ChangeDetectionStrategy, Component, input, output.
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
// MatSelectChange: the event Material emits when the user picks an option.
import { MatSelectChange, MatSelectModule } from '@angular/material/select';
// Our own code from ../../core/api/models: TaskStatus.
import { TaskStatus } from '../../core/api/models';
// Our own code from ../../shared/badges/badges: StatusBadge.
import { StatusBadge } from '../../shared/badges/badges';
// Our own code from ../../shared/pipes/labels.pipe: StatusLabelPipe.
import { StatusLabelPipe } from '../../shared/pipes/labels.pipe';

/**
 * Status picker offering only the transitions the API allows for the caller (FR-42). The select
 * always shows the server's status: after a choice it snaps back and emits, and the new status
 * appears once the parent has reloaded the task. Without allowed transitions it is a plain badge.
 */
@Component({
  selector: 'app-status-select',
  imports: [MatSelectModule, StatusBadge, StatusLabelPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <!-- With at least one allowed move: a dropdown. Otherwise (for example an assignee looking at a DONE
         task): just a read-only badge. -->
    @if (allowedTransitions().length > 0) {
      <!-- aria-label gives the control an accessible name; panelWidth="" lets the list size itself. -->
      <mat-select
        class="status-select"
        [value]="status()"
        [disabled]="disabled()"
        [aria-label]="label()"
        panelWidth=""
        (selectionChange)="choose($event)"
      >
        <!-- What the closed dropdown displays: the current status as a badge. -->
        <mat-select-trigger><app-status-badge [status]="status()" /></mat-select-trigger>
        <!-- The current status is listed but disabled, so it is clear it is not a choice. -->
        <mat-option [value]="status()" disabled>{{ status() | statusLabel }} (current)</mat-option>
        <!-- Only the moves the backend will accept. -->
        @for (target of allowedTransitions(); track target) {
          <!-- Element <mat-option> (Angular component). -->
          <mat-option [value]="target">{{ target | statusLabel }}</mat-option>
        }
      </mat-select>
    } @else {
      <!-- Element <app-status-badge> (Angular component). -->
      <app-status-badge [status]="status()" />
    }
  `,
  // Property styles: `.
  styles: `
    /* Style rule for .status-select. */
    .status-select {
      /* Smallest width: 150px. */
      min-width: 150px;
    }
  `,
})
// Declares the class StatusSelect.
export class StatusSelect {
  // Property status: input.required<TaskStatus>().
  readonly status = input.required<TaskStatus>();
  // Property allowedTransitions: input<readonly TaskStatus[]>([]).
  readonly allowedTransitions = input<readonly TaskStatus[]>([]);
  // Property disabled: input(false).
  readonly disabled = input(false);
  /** Accessible name, e.g. "Change status of Prepare deck". */
  readonly label = input('Change status');
  // Emitted with the newly requested status.
  readonly statusChange = output<TaskStatus>();

  // Method: choose.
  protected choose(event: MatSelectChange<TaskStatus>): void {
    // What the user picked.
    const target = event.value;
    // Immediately snap the control back to the real status; it changes only after the server confirms
    // and the page reloads, so the screen never shows a status the server did not accept.
    event.source.value = this.status();
    // Ignore a re-pick of the current status.
    if (target !== this.status()) {
      // Call emit on this.statusChange.
      this.statusChange.emit(target);
    }
  }
}
