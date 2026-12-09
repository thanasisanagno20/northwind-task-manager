import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { MatSelectChange, MatSelectModule } from '@angular/material/select';
import { TaskStatus } from '../../core/api/models';
import { StatusBadge } from '../../shared/badges/badges';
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
    @if (allowedTransitions().length > 0) {
      <mat-select
        class="status-select"
        [value]="status()"
        [disabled]="disabled()"
        [aria-label]="label()"
        panelWidth=""
        (selectionChange)="choose($event)"
      >
        <mat-select-trigger><app-status-badge [status]="status()" /></mat-select-trigger>
        <mat-option [value]="status()" disabled>{{ status() | statusLabel }} (current)</mat-option>
        @for (target of allowedTransitions(); track target) {
          <mat-option [value]="target">{{ target | statusLabel }}</mat-option>
        }
      </mat-select>
    } @else {
      <app-status-badge [status]="status()" />
    }
  `,
  styles: `
    .status-select {
      min-width: 150px;
    }
  `,
})
export class StatusSelect {
  readonly status = input.required<TaskStatus>();
  readonly allowedTransitions = input<readonly TaskStatus[]>([]);
  readonly disabled = input(false);
  /** Accessible name, e.g. "Change status of Prepare deck". */
  readonly label = input('Change status');
  readonly statusChange = output<TaskStatus>();

  protected choose(event: MatSelectChange<TaskStatus>): void {
    const target = event.value;
    event.source.value = this.status();
    if (target !== this.status()) {
      this.statusChange.emit(target);
    }
  }
}
