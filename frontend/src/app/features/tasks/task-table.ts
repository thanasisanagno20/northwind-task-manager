import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatTableModule } from '@angular/material/table';
import { TaskStatus, TaskSummary } from '../../core/api/models';
import { OverdueBadge, PriorityBadge } from '../../shared/badges/badges';
import { DueDatePipe } from '../../shared/pipes/due-date.pipe';
import { StatusSelect } from './status-select';

/**
 * Task rows (FR-13) in the order the API returned them (newest first, FR-12; never re-sorted
 * here). Overdue rows get a highlight and an "Overdue" badge based on the API's `overdue` flag
 * (FR-45). The status cell offers only the row's `allowedTransitions` (FR-42).
 */
@Component({
  selector: 'app-task-table',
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
    <table mat-table [dataSource]="tasks()" [trackBy]="trackById" class="task-table">
      <caption class="visually-hidden">
        {{
          caption()
        }}
      </caption>

      <ng-container matColumnDef="title">
        <th mat-header-cell *matHeaderCellDef scope="col">Title</th>
        <td mat-cell *matCellDef="let task">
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
            <time [attr.datetime]="task.dueDate">{{ task.dueDate | dueDate }}</time>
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
        <th mat-header-cell *matHeaderCellDef scope="col">{{ createdByLabel() }}</th>
        <td mat-cell *matCellDef="let task">{{ task.createdBy.fullName }}</td>
      </ng-container>

      <ng-container matColumnDef="createdAt">
        <th mat-header-cell *matHeaderCellDef scope="col">Created at</th>
        <td mat-cell *matCellDef="let task">
          <time [attr.datetime]="task.createdAt">{{
            task.createdAt | date: 'd MMM y, HH:mm'
          }}</time>
        </td>
      </ng-container>

      <ng-container matColumnDef="actions">
        <th mat-header-cell *matHeaderCellDef scope="col">
          <span class="visually-hidden">Actions</span>
        </th>
        <td mat-cell *matCellDef="let task" class="actions">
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

      <tr mat-header-row *matHeaderRowDef="columns()"></tr>
      <tr
        mat-row
        *matRowDef="let task; columns: columns()"
        [class.overdue-row]="task.overdue"
        [attr.data-task-id]="task.id"
      ></tr>
    </table>
  `,
  styles: `
    :host {
      display: block;
      overflow-x: auto;
    }
    .task-table {
      width: 100%;
    }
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
    .overdue-row {
      background: color-mix(in srgb, var(--mat-sys-error-container) 45%, transparent);
      box-shadow: inset 4px 0 0 var(--mat-sys-error);
    }
  `,
})
export class TaskTable {
  readonly tasks = input.required<readonly TaskSummary[]>();
  readonly isAssigner = input(false);
  /** Rows with a request in flight; their controls are disabled. */
  readonly busyIds = input<ReadonlySet<number>>(new Set());

  /** Emitted when a user opens a row's details. */
  readonly open = output<TaskSummary>();
  /** Emitted when an assigner asks to edit a row. */
  readonly edit = output<TaskSummary>();
  /** Emitted when an assigner asks to delete a row (the page confirms first). */
  readonly remove = output<TaskSummary>();
  /** Emitted when a user picks one of the row's allowed transitions. */
  readonly statusChange = output<{ task: TaskSummary; status: TaskStatus }>();

  /** Assigners get edit/delete actions; assignees cannot (the backend enforces it, FR-33). */
  protected readonly columns = computed(() => {
    const base = ['title', 'status', 'priority', 'dueDate', 'assignee', 'createdBy', 'createdAt'];
    return this.isAssigner() ? [...base, 'actions'] : base;
  });

  /** Assignees see who handed them the task (FR-31); assigners see the author. */
  protected readonly createdByLabel = computed(() =>
    this.isAssigner() ? 'Created by' : 'Assigned by',
  );

  protected readonly caption = computed(() =>
    this.isAssigner() ? 'All tasks, newest first' : 'Tasks assigned to you, newest first',
  );

  protected trackById(_: number, task: TaskSummary): number {
    return task.id;
  }
}
