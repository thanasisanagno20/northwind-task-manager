import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  computed,
  effect,
  inject,
  signal,
  untracked,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Subscription } from 'rxjs';
import { TaskDetails, TaskFilter, TaskStatus, TaskSummary, UserRef } from '../../core/api/models';
import {
  STATUS_CONFLICT_MESSAGE,
  isProblemKind,
  problemMessage,
  toProblem,
} from '../../core/api/problem-details';
import { TaskApi } from '../../core/api/task-api';
import { UserApi } from '../../core/api/user-api';
import { AuthService } from '../../core/auth/auth.service';
import { Notifier } from '../../core/notifications/notifier';
import { Header } from '../../shared/header/header';
import { ConfirmDialog, ConfirmDialogData } from './confirm-dialog';
import { TaskDetailsDialog, TaskDetailsDialogData } from './task-details-dialog';
import { TaskFilters } from './task-filters';
import { TaskFormDialog, TaskFormDialogData } from './task-form-dialog';
import { TaskTable } from './task-table';

/** The single routed page (FR-05): task list with every other interaction in dialogs. */
@Component({
  selector: 'app-task-list-page',
  imports: [Header, TaskFilters, TaskTable, MatButtonModule, MatProgressBarModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-header />
    <main class="page">
      <div class="toolbar">
        <h1>{{ auth.isAssigner() ? 'All tasks' : 'My tasks' }}</h1>
        @if (auth.isAssigner()) {
          <button mat-flat-button type="button" (click)="openCreate()">New task</button>
        }
      </div>

      @if (auth.isAssigner()) {
        <app-task-filters
          [filter]="filter()"
          [assignees]="assignees()"
          [assigneesUnavailable]="assigneesUnavailable()"
          (filterChange)="applyFilter($event)"
        />
      }

      @if (loading()) {
        <mat-progress-bar mode="indeterminate" aria-label="Loading tasks" />
      }

      @if (loadError()) {
        <div class="state error" role="alert">
          <p>The tasks could not be loaded.</p>
          <button mat-stroked-button type="button" (click)="reload()">Try again</button>
        </div>
      } @else if (!loading() && tasks().length === 0) {
        <p class="state empty">
          {{ emptyMessage() }}
        </p>
      } @else if (tasks().length > 0) {
        <app-task-table
          [tasks]="tasks()"
          [isAssigner]="auth.isAssigner()"
          [busyIds]="busyIds()"
          (open)="openDetails($event)"
          (edit)="openEdit($event)"
          (remove)="confirmDelete($event)"
          (statusChange)="changeStatus($event.task, $event.status)"
        />
      }
    </main>
  `,
  styles: `
    .page {
      padding: 16px 24px;
      max-width: 1400px;
      margin: 0 auto;
    }
    .toolbar {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 16px;
      margin-bottom: 8px;
    }
    h1 {
      font: var(--mat-sys-headline-small);
      margin: 0;
      flex: 1 1 auto;
    }
    .state {
      padding: 24px 0;
    }
    .error {
      color: var(--mat-sys-error);
    }
  `,
})
export class TaskListPage implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly taskApi = inject(TaskApi);
  private readonly userApi = inject(UserApi);
  private readonly destroyRef = inject(DestroyRef);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);

  protected readonly tasks = signal<readonly TaskSummary[]>([]);
  protected readonly loading = signal(false);
  protected readonly loadError = signal(false);
  protected readonly filter = signal<TaskFilter>({});
  protected readonly assignees = signal<readonly UserRef[]>([]);
  protected readonly assigneesUnavailable = signal(false);
  /** Ids of rows with a status change or delete in flight. */
  protected readonly busyIds = signal<ReadonlySet<number>>(new Set());

  private listRequest?: Subscription;
  private assigneesRequested = false;

  constructor() {
    // The role can switch from the token hint to the /api/me answer, so react to it.
    effect(() => {
      if (this.auth.isAssigner() && !this.assigneesRequested) {
        untracked(() => this.loadAssignees());
      }
    });
  }

  ngOnInit(): void {
    this.reload();
  }

  protected readonly emptyMessage = computed(() => {
    const { status, assigneeId } = this.filter();
    if (status || assigneeId) {
      return 'No tasks match the selected filters.';
    }
    return this.auth.isAssigner() ? 'No tasks yet.' : 'No tasks are assigned to you yet.';
  });

  /** Sends the new filter to the backend (filtering happens server-side, FR-11). */
  protected applyFilter(filter: TaskFilter): void {
    this.filter.set(filter);
    this.reload();
  }

  /** Details, history and comments; reloads unless the dialog reports that nothing changed. */
  protected openDetails(task: TaskSummary): void {
    this.dialog
      .open<TaskDetailsDialog, TaskDetailsDialogData, boolean>(TaskDetailsDialog, {
        data: { taskId: task.id },
        width: '760px',
        maxWidth: '95vw',
        autoFocus: 'dialog',
      })
      .afterClosed()
      .subscribe((changed) => {
        // `undefined` (Escape, backdrop) may follow a change, so only `false` skips the reload.
        if (changed !== false) {
          this.reload();
        }
      });
  }

  protected openCreate(): void {
    this.openForm({}, 'Task created.');
  }

  protected openEdit(task: TaskSummary): void {
    this.openForm({ taskId: task.id }, 'Task saved.');
  }

  private openForm(data: TaskFormDialogData, successMessage: string): void {
    this.dialog
      .open<TaskFormDialog, TaskFormDialogData, TaskDetails>(TaskFormDialog, {
        data,
        width: '640px',
        maxWidth: '95vw',
        autoFocus: 'first-tabbable',
      })
      .afterClosed()
      .subscribe((saved) => {
        if (saved) {
          this.notifier.info(successMessage);
          this.reload();
        }
      });
  }

  /**
   * PATCHes the status, then reloads so the row shows the new status and its new allowed
   * transitions. A 409 (transition not allowed, or changed meanwhile) shows the server's `detail`.
   */
  protected changeStatus(task: TaskSummary, status: TaskStatus): void {
    this.markBusy(task.id, true);
    this.taskApi
      .changeStatus(task.id, status, task.version)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.markBusy(task.id, false);
          this.reload();
        },
        error: (error: unknown) => {
          this.markBusy(task.id, false);
          this.reportRowError(error, 'The status could not be changed.', STATUS_CONFLICT_MESSAGE);
        },
      });
  }

  /** Asks for confirmation, then deletes the task with its history and comments (FR-23). */
  protected confirmDelete(task: TaskSummary): void {
    this.dialog
      .open<ConfirmDialog, ConfirmDialogData, boolean>(ConfirmDialog, {
        data: {
          title: 'Delete task?',
          message: `"${task.title}" will be deleted together with its status history and comments. This cannot be undone.`,
          confirmLabel: 'Delete',
        },
        role: 'alertdialog',
      })
      .afterClosed()
      .subscribe((confirmed) => {
        if (confirmed) {
          this.delete(task);
        }
      });
  }

  private delete(task: TaskSummary): void {
    this.markBusy(task.id, true);
    this.taskApi
      .delete(task.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.markBusy(task.id, false);
          this.notifier.info('Task deleted.');
          this.reload();
        },
        error: (error: unknown) => {
          this.markBusy(task.id, false);
          this.reportRowError(error, 'The task could not be deleted.');
        },
      });
  }

  /**
   * Explains 404/409 (both mean the row is out of date) and refreshes the list. Other failures
   * (401/403/network/5xx) were already announced by the global error interceptor.
   */
  private reportRowError(error: unknown, fallback: string, staleMessage?: string): void {
    const problem = toProblem(error);
    if (problem.status === 404) {
      this.notifier.error('This task no longer exists.');
      this.reload();
    } else if (problem.status === 409) {
      const stale = staleMessage !== undefined && isProblemKind(problem, 'concurrent-modification');
      this.notifier.error(stale ? staleMessage : problemMessage(problem, fallback));
      this.reload();
    } else if (problem.status === 400) {
      this.notifier.error(problemMessage(problem, fallback));
    }
  }

  private markBusy(id: number, busy: boolean): void {
    this.busyIds.update((ids) => {
      const next = new Set(ids);
      if (busy) {
        next.add(id);
      } else {
        next.delete(id);
      }
      return next;
    });
  }

  /** Fetches the list again; rows keep the server's order. A newer request cancels an older one. */
  reload(): void {
    this.listRequest?.unsubscribe();
    this.loading.set(true);
    this.loadError.set(false);
    this.listRequest = this.taskApi
      .list(this.filter())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (tasks) => {
          this.tasks.set(tasks);
          this.loading.set(false);
        },
        error: () => {
          this.loadError.set(true);
          this.loading.set(false);
        },
      });
  }

  private loadAssignees(): void {
    this.assigneesRequested = true;
    this.userApi
      .assignees()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (assignees) => {
          this.assignees.set(assignees);
          this.assigneesUnavailable.set(false);
        },
        error: () => this.assigneesUnavailable.set(true),
      });
  }
}
