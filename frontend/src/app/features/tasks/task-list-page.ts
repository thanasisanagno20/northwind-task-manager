// effect = run code whenever signals it reads change; untracked = read signals inside it without subscribing to them.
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
// Opens modal dialogs.
import { MatDialog } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
// Handle for a running subscription; unsubscribing cancels the underlying HTTP request.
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
  // Child components and Material modules this template uses.
  imports: [Header, TaskFilters, TaskTable, MatButtonModule, MatProgressBarModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <!-- Top bar with the user and Logout. -->
    <app-header />
    <main class="page">
      <div class="toolbar">
        <!-- Assigners see everybody's tasks, assignees only their own. -->
        <h1>{{ auth.isAssigner() ? 'All tasks' : 'My tasks' }}</h1>
        <!-- Only an assigner can create tasks; the button does not exist for assignees. -->
        @if (auth.isAssigner()) {
          <button mat-flat-button type="button" (click)="openCreate()">New task</button>
        }
      </div>

      <!-- Filters by status and assignee: assigners only. [x] passes data down, (y) receives events up. -->
      @if (auth.isAssigner()) {
        <app-task-filters
          [filter]="filter()"
          [assignees]="assignees()"
          [assigneesUnavailable]="assigneesUnavailable()"
          (filterChange)="applyFilter($event)"
        />
      }

      <!-- A thin animated bar while the list is being fetched. -->
      @if (loading()) {
        <mat-progress-bar mode="indeterminate" aria-label="Loading tasks" />
      }

      <!-- Three mutually exclusive states: error, empty, or the table. -->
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
        <!-- Events from the table become actions of this page. -->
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
  // Services this page needs (authentication state, the API clients, dialogs, toast messages).
  protected readonly auth = inject(AuthService);
  private readonly taskApi = inject(TaskApi);
  private readonly userApi = inject(UserApi);
  // Lets us tie subscriptions to the lifetime of this page.
  private readonly destroyRef = inject(DestroyRef);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);

  // Screen state, kept as signals so the template updates automatically when they change.
  // The list currently shown.
  protected readonly tasks = signal<readonly TaskSummary[]>([]);
  // True while the list request is running.
  protected readonly loading = signal(false);
  // True when the last list request failed.
  protected readonly loadError = signal(false);
  // The current filter selection.
  protected readonly filter = signal<TaskFilter>({});
  // People an assigner can pick in the filter dropdown.
  protected readonly assignees = signal<readonly UserRef[]>([]);
  // True when loading that list failed (Keycloak down).
  protected readonly assigneesUnavailable = signal(false);
  /** Ids of rows with a status change or delete in flight. */
  protected readonly busyIds = signal<ReadonlySet<number>>(new Set());

  // The running list request, so a newer one can cancel it.
  private listRequest?: Subscription;
  // Makes sure the assignee list is fetched only once.
  private assigneesRequested = false;

  constructor() {
    // The role can switch from the token hint to the /api/me answer, so react to it.
    effect(() => {
      // Fetch the assignees once, as soon as we know the user is an assigner.
      if (this.auth.isAssigner() && !this.assigneesRequested) {
        untracked(() => this.loadAssignees());
      }
    });
  }

  // Runs once when the page appears: load the first list.
  ngOnInit(): void {
    this.reload();
  }

  // Text shown when the list is empty; it depends on whether a filter is active and on the role.
  protected readonly emptyMessage = computed(() => {
    const { status, assigneeId } = this.filter();
    if (status || assigneeId) {
      return 'No tasks match the selected filters.';
    }
    return this.auth.isAssigner() ? 'No tasks yet.' : 'No tasks are assigned to you yet.';
  });

  /** Sends the new filter to the backend (filtering happens server-side, FR-11). */
  protected applyFilter(filter: TaskFilter): void {
    // Remember the filter, then fetch the list again with it.
    this.filter.set(filter);
    this.reload();
  }

  /** Details, history and comments; reloads unless the dialog reports that nothing changed. */
  protected openDetails(task: TaskSummary): void {
    this.dialog
      .open<TaskDetailsDialog, TaskDetailsDialogData, boolean>(TaskDetailsDialog, {
        // Data handed to the dialog component.
        data: { taskId: task.id },
        width: '760px',
        // Never wider than 95% of the screen (phones).
        maxWidth: '95vw',
        // Focus the dialog itself (not a button) so screen readers read its title first.
        autoFocus: 'dialog',
      })
      // afterClosed emits once, with whatever the dialog returned when it closed.
      .afterClosed()
      .subscribe((changed) => {
        // `undefined` (Escape, backdrop) may follow a change, so only `false` skips the reload.
        if (changed !== false) {
          this.reload();
        }
      });
  }

  // Opens the form empty (no taskId means "create").
  protected openCreate(): void {
    this.openForm({}, 'Task created.');
  }

  // Opens the form filled with an existing task.
  protected openEdit(task: TaskSummary): void {
    this.openForm({ taskId: task.id }, 'Task saved.');
  }

  // Shared by create and edit.
  private openForm(data: TaskFormDialogData, successMessage: string): void {
    this.dialog
      .open<TaskFormDialog, TaskFormDialogData, TaskDetails>(TaskFormDialog, {
        data,
        width: '640px',
        maxWidth: '95vw',
        // Focus the first input so the user can start typing.
        autoFocus: 'first-tabbable',
      })
      .afterClosed()
      .subscribe((saved) => {
        // The dialog returns the saved task, or nothing when the user cancelled.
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
    // Disable the row's controls while the request is running.
    this.markBusy(task.id, true);
    this.taskApi
      // The version is the one shown on screen; if someone else changed the task, the server answers 409.
      .changeStatus(task.id, status, task.version)
      // Cancel the request if the page is closed meanwhile.
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.markBusy(task.id, false);
          this.reload();
        },
        error: (error: unknown) => {
          this.markBusy(task.id, false);
          // A stale version gets the special message; other 409s show the server's explanation.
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
        // alertdialog tells assistive technology that this interrupts the user and needs an answer.
        role: 'alertdialog',
      })
      .afterClosed()
      .subscribe((confirmed) => {
        // Only an explicit "Delete" click returns true.
        if (confirmed) {
          this.delete(task);
        }
      });
  }

  // Performs the delete after the user confirmed.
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
    // 404: somebody deleted it meanwhile.
    if (problem.status === 404) {
      this.notifier.error('This task no longer exists.');
      this.reload();
      // 409: the row is out of date or the move is not allowed.
    } else if (problem.status === 409) {
      const stale = staleMessage !== undefined && isProblemKind(problem, 'concurrent-modification');
      this.notifier.error(stale ? staleMessage : problemMessage(problem, fallback));
      this.reload();
      // 400: nothing to refresh, just say why.
    } else if (problem.status === 400) {
      this.notifier.error(problemMessage(problem, fallback));
    }
  }

  // Adds or removes a task id from the "busy" set. Signals need a NEW object to notice a change,
  // so the set is copied instead of modified in place.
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
    // Cancel a still-running older request so a slow answer can never overwrite a newer one.
    this.listRequest?.unsubscribe();
    this.loading.set(true);
    this.loadError.set(false);
    this.listRequest = this.taskApi
      .list(this.filter())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (tasks) => {
          // Show the rows exactly in the server's order (newest first).
          this.tasks.set(tasks);
          this.loading.set(false);
        },
        error: () => {
          // The template then shows the "could not be loaded" block with a retry button.
          this.loadError.set(true);
          this.loading.set(false);
        },
      });
  }

  // Fetches the people an assigner can filter by.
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
        // The filter then shows a note instead of a dropdown that would be empty by mistake.
        error: () => this.assigneesUnavailable.set(true),
      });
  }
}
