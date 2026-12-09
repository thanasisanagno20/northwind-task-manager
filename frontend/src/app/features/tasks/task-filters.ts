import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { TASK_STATUSES, TaskFilter, TaskStatus, UserRef } from '../../core/api/models';
import { StatusLabelPipe } from '../../shared/pipes/labels.pipe';

/**
 * Status and assignee filters for assigners (FR-24, FR-25). Stateless: it shows `filter` and emits
 * the next filter; the page sends it to the backend, which does the filtering (FR-11).
 */
@Component({
  selector: 'app-task-filters',
  imports: [MatFormFieldModule, MatSelectModule, MatButtonModule, StatusLabelPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form
      class="filters"
      role="search"
      aria-label="Filter tasks"
      (submit)="$event.preventDefault()"
    >
      <mat-form-field subscriptSizing="dynamic">
        <mat-label>Status</mat-label>
        <mat-select
          [value]="filter().status ?? null"
          (valueChange)="changed({ status: $event })"
          data-testid="status-filter"
        >
          <mat-option [value]="null">All statuses</mat-option>
          @for (status of statuses; track status) {
            <mat-option [value]="status">{{ status | statusLabel }}</mat-option>
          }
        </mat-select>
      </mat-form-field>

      <mat-form-field subscriptSizing="dynamic">
        <mat-label>Assignee</mat-label>
        <mat-select
          [value]="filter().assigneeId ?? null"
          (valueChange)="changed({ assigneeId: $event })"
          [disabled]="assigneesUnavailable()"
          data-testid="assignee-filter"
        >
          <mat-option [value]="null">All assignees</mat-option>
          @for (assignee of assignees(); track assignee.id) {
            <mat-option [value]="assignee.id">{{ assignee.fullName }}</mat-option>
          }
        </mat-select>
        @if (assigneesUnavailable()) {
          <mat-hint>Assignee list unavailable</mat-hint>
        }
      </mat-form-field>

      @if (filter().status || filter().assigneeId) {
        <button mat-button type="button" (click)="filterChange.emit({})">Clear filters</button>
      }
    </form>
  `,
  styles: `
    .filters {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 12px;
    }
    mat-form-field {
      width: 220px;
    }
  `,
})
export class TaskFilters {
  readonly filter = input<TaskFilter>({});
  readonly assignees = input<readonly UserRef[]>([]);
  readonly assigneesUnavailable = input(false);
  readonly filterChange = output<TaskFilter>();

  protected readonly statuses: readonly TaskStatus[] = TASK_STATUSES;

  protected changed(change: TaskFilter): void {
    this.filterChange.emit({ ...this.filter(), ...change });
  }
}
