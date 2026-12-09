import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { MatTableModule } from '@angular/material/table';
import { TaskSummary } from '../../core/api/models';
import { OverdueBadge, PriorityBadge, StatusBadge } from '../../shared/badges/badges';
import { DueDatePipe } from '../../shared/pipes/due-date.pipe';

/**
 * Task rows (FR-13) in the order the API returned them (newest first, FR-12; never re-sorted
 * here). Overdue rows get a highlight and an "Overdue" badge based on the API's `overdue` flag
 * (FR-45).
 */
@Component({
  selector: 'app-task-table',
  imports: [MatTableModule, DatePipe, DueDatePipe, StatusBadge, PriorityBadge, OverdueBadge],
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
          <span class="title">{{ task.title }}</span>
        </td>
      </ng-container>

      <ng-container matColumnDef="status">
        <th mat-header-cell *matHeaderCellDef scope="col">Status</th>
        <td mat-cell *matCellDef="let task"><app-status-badge [status]="task.status" /></td>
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
    .title {
      font-weight: 500;
    }
    .due {
      display: inline-flex;
      align-items: center;
      gap: 8px;
      flex-wrap: wrap;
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

  protected readonly columns = computed(() => [
    'title',
    'status',
    'priority',
    'dueDate',
    'assignee',
    'createdBy',
    'createdAt',
  ]);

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
