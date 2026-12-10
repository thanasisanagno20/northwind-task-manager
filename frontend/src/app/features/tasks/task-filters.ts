// Angular core: ChangeDetectionStrategy, Component, input, output.
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
// Angular Material buttons: MatButtonModule.
import { MatButtonModule } from '@angular/material/button';
// Material form field and dropdown components.
import { MatFormFieldModule } from '@angular/material/form-field';
// Angular Material select (drop-down): MatSelectModule.
import { MatSelectModule } from '@angular/material/select';
// Our own code from ../../core/api/models: TASK_STATUSES, TaskFilter, TaskStatus, UserRef.
import { TASK_STATUSES, TaskFilter, TaskStatus, UserRef } from '../../core/api/models';
// Our own code from ../../shared/pipes/labels.pipe: StatusLabelPipe.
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
    <!-- role="search" marks this as a search/filter landmark for screen readers. Submitting is blocked: there is
         no submit button, the filter applies as soon as a value changes. -->
    <form
      class="filters"
      role="search"
      aria-label="Filter tasks"
      (submit)="$event.preventDefault()"
    >
      <mat-form-field subscriptSizing="dynamic">
        <mat-label>Status</mat-label>
        <!-- [value] shows the current filter; (valueChange) reports the user's choice upward. -->
        <mat-select
          [value]="filter().status ?? null"
          (valueChange)="changed({ status: $event })"
          data-testid="status-filter"
        >
          <!-- null means "no filter". -->
          <mat-option [value]="null">All statuses</mat-option>
          <!-- One option per status; track status tells Angular how to identify each item. -->
          @for (status of statuses; track status) {
            <mat-option [value]="status">{{ status | statusLabel }}</mat-option>
          }
        </mat-select>
      </mat-form-field>

      <mat-form-field subscriptSizing="dynamic">
        <mat-label>Assignee</mat-label>
        <!-- Disabled when the assignee list could not be loaded (Keycloak down). -->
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

      <!-- The reset button appears only while a filter is active. -->
      @if (filter().status || filter().assigneeId) {
        <button mat-button type="button" (click)="filterChange.emit({})">Clear filters</button>
      }
    </form>
  `,
  styles: `
    /* Fields sit in a row and wrap onto the next line on narrow screens. */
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
  // Current filter, passed in by the page.
  readonly filter = input<TaskFilter>({});
  readonly assignees = input<readonly UserRef[]>([]);
  readonly assigneesUnavailable = input(false);
  // Emitted with the complete new filter whenever the user changes something.
  readonly filterChange = output<TaskFilter>();

  // The options of the status dropdown.
  protected readonly statuses: readonly TaskStatus[] = TASK_STATUSES;

  protected changed(change: TaskFilter): void {
    // Keep the other filter and overwrite only the part that changed.
    this.filterChange.emit({ ...this.filter(), ...change });
  }
}
