// Angular's built-in date formatter pipe.
import { DatePipe } from '@angular/common';
// Angular core: ChangeDetectionStrategy, Component, computed, input, output.
import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
// Angular Material buttons: MatButtonModule.
import { MatButtonModule } from '@angular/material/button';
// Angular Material's data table.
import { MatTableModule } from '@angular/material/table';
// Our own code from ../../core/api/models: TaskStatus, TaskSummary.
import { TaskStatus, TaskSummary } from '../../core/api/models';
// Our own code from ../../shared/badges/badges: OverdueBadge, PriorityBadge.
import { OverdueBadge, PriorityBadge } from '../../shared/badges/badges';
// Our own code from ../../shared/pipes/due-date.pipe: DueDatePipe.
import { DueDatePipe } from '../../shared/pipes/due-date.pipe';
// Our own code from ./status-select: StatusSelect.
import { StatusSelect } from './status-select';

/**
 * Task rows (FR-13) in the order the API returned them (newest first, FR-12; never re-sorted
 * here). Overdue rows get a highlight and an "Overdue" badge based on the API's `overdue` flag
 * (FR-45). The status cell offers only the row's `allowedTransitions` (FR-42).
 */
@Component({
  selector: 'app-task-table',
  // Everything the template uses must be listed here (standalone components have no NgModule).
  imports: [
    MatTableModule,
    MatButtonModule,
    DatePipe,
    DueDatePipe,
    StatusSelect,
    PriorityBadge,
    OverdueBadge,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <!-- The table reads its rows from tasks(); trackBy lets Angular reuse the existing row elements when the
         list reloads instead of re-creating every row (keeps focus and avoids flicker). -->
    <table mat-table [dataSource]="tasks()" [trackBy]="trackById" class="task-table">
      <!-- Invisible caption: screen-reader users hear what the table contains. -->
      <caption class="visually-hidden">
        {{
          caption()
        }}
      </caption>

      <!-- Each ng-container defines one column: its header cell and how a cell is drawn for a row. -->
      <ng-container matColumnDef="title">
        <th mat-header-cell *matHeaderCellDef scope="col">Title</th>
        <td mat-cell *matCellDef="let task">
          <!-- The title is a button (not a link) because it opens a dialog; the aria-label names the task
               for screen readers. {{ }} prints text safely: HTML in a title is shown as text, never run. -->
          <button
            type="button"
            class="title-link"
            (click)="open.emit(task)"
            [attr.aria-label]="'Open details of ' + task.title"
          >
            {{ task.title }}
          </button>
        </td>
      </ng-container>

      <ng-container matColumnDef="status">
        <th mat-header-cell *matHeaderCellDef scope="col">Status</th>
        <td mat-cell *matCellDef="let task">
          <!-- Dropdown that offers only the transitions this user may perform on this row. -->
          <app-status-select
            [status]="task.status"
            [allowedTransitions]="task.allowedTransitions"
            [disabled]="busyIds().has(task.id)"
            [label]="'Change status of ' + task.title"
            (statusChange)="statusChange.emit({ task, status: $event })"
          />
        </td>
      </ng-container>

      <ng-container matColumnDef="priority">
        <th mat-header-cell *matHeaderCellDef scope="col">Priority</th>
        <td mat-cell *matCellDef="let task"><app-priority-badge [priority]="task.priority" /></td>
      </ng-container>

      <ng-container matColumnDef="dueDate">
        <th mat-header-cell *matHeaderCellDef scope="col">Due date</th>
        <td mat-cell *matCellDef="let task">
          <span class="due">
            <!-- <time> gives the machine-readable date; the pipe formats it for people. -->
            <time [attr.datetime]="task.dueDate">{{ task.dueDate | dueDate }}</time>
            <!-- The overdue flag is computed by the backend, so the UI never disagrees with the API. -->
            @if (task.overdue) {
              <app-overdue-badge />
            }
          </span>
        </td>
      </ng-container>

      <ng-container matColumnDef="assignee">
        <th mat-header-cell *matHeaderCellDef scope="col">Assignee</th>
        <td mat-cell *matCellDef="let task">{{ task.assignee.fullName }}</td>
      </ng-container>

      <ng-container matColumnDef="createdBy">
        <!-- The header text depends on the role ("Created by" for assigners, "Assigned by" for assignees). -->
        <th mat-header-cell *matHeaderCellDef scope="col">{{ createdByLabel() }}</th>
        <td mat-cell *matCellDef="let task">{{ task.createdBy.fullName }}</td>
      </ng-container>

      <ng-container matColumnDef="createdAt">
        <th mat-header-cell *matHeaderCellDef scope="col">Created at</th>
        <td mat-cell *matCellDef="let task">
          <!-- The date pipe formats the UTC timestamp in the browser's local time zone. -->
          <time [attr.datetime]="task.createdAt">{{
            task.createdAt | date: 'd MMM y, HH:mm'
          }}</time>
        </td>
      </ng-container>

      <ng-container matColumnDef="actions">
        <th mat-header-cell *matHeaderCellDef scope="col">
          <!-- No visible header text for the buttons column, but screen readers still get a name. -->
          <span class="visually-hidden">Actions</span>
        </th>
        <td mat-cell *matCellDef="let task" class="actions">
          <!-- Edit/Delete exist only in the assigner's column list (see columns()). The component just
               emits events; the page decides what to do. -->
          <button
            mat-button
            type="button"
            (click)="edit.emit(task)"
            [attr.aria-label]="'Edit task ' + task.title"
          >
            Edit
          </button>
          <button
            mat-button
            type="button"
            class="delete"
            [disabled]="busyIds().has(task.id)"
            (click)="remove.emit(task)"
            [attr.aria-label]="'Delete task ' + task.title"
          >
            Delete
          </button>
        </td>
      </ng-container>

      <!-- Which columns appear, in which order. -->
      <tr mat-header-row *matHeaderRowDef="columns()"></tr>
      <!-- data-task-id lets automated tests find a specific row. -->
      <tr
        mat-row
        *matRowDef="let task; columns: columns()"
        [class.overdue-row]="task.overdue"
        [attr.data-task-id]="task.id"
      ></tr>
    </table>
  `,
  styles: `
    /* Wide tables scroll sideways inside their box instead of breaking the page layout. */
    :host {
      display: block;
      overflow-x: auto;
    }
    .task-table {
      width: 100%;
    }
    /* The title button looks like a link: reset the default button look first, then add link styling. */
    .title-link {
      all: unset;
      cursor: pointer;
      font-weight: 500;
      color: var(--mat-sys-primary);
      text-decoration: underline;
      text-underline-offset: 2px;
      overflow-wrap: break-word;
    }
    /* On narrow screens the table scrolls sideways instead of squeezing titles to one letter per line. */
    .mat-column-title {
      min-width: 14rem;
    }
    .mat-column-dueDate,
    .mat-column-createdAt {
      white-space: nowrap;
    }
    /* A clear outline for keyboard users (:focus-visible shows only for keyboard focus). */
    .title-link:focus-visible {
      outline: 2px solid var(--mat-sys-primary);
      outline-offset: 2px;
    }
    .due {
      display: inline-flex;
      align-items: center;
      gap: 8px;
      flex-wrap: wrap;
    }
    .actions {
      white-space: nowrap;
      text-align: end;
    }
    .delete {
      color: var(--mat-sys-error);
    }
    /* Overdue rows: tinted background plus a red bar on the left (not colour alone, a text badge too). */
    .overdue-row {
      background: color-mix(in srgb, var(--mat-sys-error-container) 45%, transparent);
      box-shadow: inset 4px 0 0 var(--mat-sys-error);
    }
  `,
})
export class TaskTable {
  // Inputs: data passed in by the parent page.
  readonly tasks = input.required<readonly TaskSummary[]>();
  readonly isAssigner = input(false);
  /** Rows with a request in flight; their controls are disabled. */
  readonly busyIds = input<ReadonlySet<number>>(new Set());

  /** Emitted when a user opens a row's details. */
  // Outputs: events sent up to the parent page (the table itself never calls the API).
  readonly open = output<TaskSummary>();
  /** Emitted when an assigner asks to edit a row. */
  readonly edit = output<TaskSummary>();
  /** Emitted when an assigner asks to delete a row (the page confirms first). */
  readonly remove = output<TaskSummary>();
  /** Emitted when a user picks one of the row's allowed transitions. */
  readonly statusChange = output<{ task: TaskSummary; status: TaskStatus }>();

  /** Assigners get edit/delete actions; assignees cannot (the backend enforces it, FR-33). */
  protected readonly columns = computed(() => {
    // Columns every user sees.
    const base = ['title', 'status', 'priority', 'dueDate', 'assignee', 'createdBy', 'createdAt'];
    // Assigners get one more column with Edit and Delete.
    return this.isAssigner() ? [...base, 'actions'] : base;
  });

  /** Assignees see who handed them the task (FR-31); assigners see the author. */
  protected readonly createdByLabel = computed(() =>
    this.isAssigner() ? 'Created by' : 'Assigned by',
  );

  // Text of the invisible table caption.
  protected readonly caption = computed(() =>
    this.isAssigner() ? 'All tasks, newest first' : 'Tasks assigned to you, newest first',
  );

  // Row identity for trackBy: the task id (the first parameter, the index, is not needed).
  protected trackById(_: number, task: TaskSummary): number {
    return task.id;
  }
}
