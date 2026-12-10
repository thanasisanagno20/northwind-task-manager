// Angular's date formatting pipe, used in the template.
import { DatePipe } from '@angular/common';
// Angular core: ChangeDetectionStrategy, Component, DestroyRef, OnInit, inject, signal.
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  inject,
  signal,
} from '@angular/core';
// Angular bridge between signals and RxJS: takeUntilDestroyed.
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
// Reactive forms power the comment form.
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
// Angular Material buttons: MatButtonModule.
import { MatButtonModule } from '@angular/material/button';
// Angular Material dialogs: MAT_DIALOG_DATA, MatDialogModule, MatDialogRef.
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
// Angular Material form field wrapper: MatFormFieldModule.
import { MatFormFieldModule } from '@angular/material/form-field';
// Angular Material text input: MatInputModule.
import { MatInputModule } from '@angular/material/input';
// Angular Material progress bar: MatProgressBarModule.
import { MatProgressBarModule } from '@angular/material/progress-bar';
// Our own code from ../../core/api/comment-api: CommentApi.
import { CommentApi } from '../../core/api/comment-api';
// Our own code from ../../core/api/history-api: HistoryApi.
import { HistoryApi } from '../../core/api/history-api';
// Our own code from ../../core/api/models: StatusHistoryEntry, TaskComment, TaskDetails, TaskStatus.
import { StatusHistoryEntry, TaskComment, TaskDetails, TaskStatus } from '../../core/api/models';
// Our own code from ../../core/api/problem-details: STATUS_CONFLICT_MESSAGE, applyProblemToForm, isProblemKind, problemMessage, toProblem.
import {
  STATUS_CONFLICT_MESSAGE,
  applyProblemToForm,
  isProblemKind,
  problemMessage,
  toProblem,
} from '../../core/api/problem-details';
// Our own code from ../../core/api/task-limits: TASK_LIMITS.
import { TASK_LIMITS } from '../../core/api/task-limits';
// Our own code from ../../core/api/task-api: TaskApi.
import { TaskApi } from '../../core/api/task-api';
// Our own code from ../../shared/badges/badges: OverdueBadge, PriorityBadge.
import { OverdueBadge, PriorityBadge } from '../../shared/badges/badges';
// Our own code from ../../shared/pipes/due-date.pipe: DueDatePipe.
import { DueDatePipe } from '../../shared/pipes/due-date.pipe';
// Our own code from ../../shared/pipes/labels.pipe: StatusLabelPipe.
import { StatusLabelPipe } from '../../shared/pipes/labels.pipe';
// Our own code from ./status-select: StatusSelect.
import { StatusSelect } from './status-select';
// Our own code from ./task-form.validators: controlError, maxTrimmedLength, notBlank, trimmedLength.
import { controlError, maxTrimmedLength, notBlank, trimmedLength } from './task-form.validators';

// The page passes only the id; the dialog loads everything else itself.
export interface TaskDetailsDialogData {
  readonly taskId: number;
}

/**
 * Read view of one task (FR-31) with its status history and comment thread (P5.7). Status can be
 * changed here too, limited to `allowedTransitions`. Closes with `true` if the task changed so
 * the list can refresh. A 404 means the task was deleted or is no longer visible to the caller.
 */
@Component({
  selector: 'app-task-details-dialog',
  imports: [
    DatePipe,
    ReactiveFormsModule,
    MatDialogModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatProgressBarModule,
    DueDatePipe,
    StatusLabelPipe,
    PriorityBadge,
    OverdueBadge,
    StatusSelect,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  // The template and styles are in separate files next to this one.
  templateUrl: './task-details-dialog.html',
  styleUrl: './task-details-dialog.scss',
})
export class TaskDetailsDialog implements OnInit {
  // The id handed over by the opener.
  private readonly data = inject<TaskDetailsDialogData>(MAT_DIALOG_DATA);
  // Used to close the dialog; it returns a boolean ("did something change?").
  private readonly dialogRef = inject<MatDialogRef<TaskDetailsDialog, boolean>>(MatDialogRef);
  // The three API clients: task, history, comments.
  private readonly taskApi = inject(TaskApi);
  private readonly historyApi = inject(HistoryApi);
  private readonly commentApi = inject(CommentApi);
  // Cancels running requests when the dialog closes.
  private readonly destroyRef = inject(DestroyRef);

  // Screen state as signals (the template re-renders when they change).
  // The loaded task (null until loaded).
  protected readonly task = signal<TaskDetails | null>(null);
  // Its status history.
  protected readonly history = signal<readonly StatusHistoryEntry[]>([]);
  // Its comments.
  protected readonly comments = signal<readonly TaskComment[]>([]);
  // True while the task is loading (starts true: loading begins at once).
  protected readonly loading = signal(true);
  // Message when the task failed to load.
  protected readonly loadError = signal<string | null>(null);
  /** The task itself returned 404: deleted, or no longer visible to the caller. */
  protected readonly gone = signal(false);
  // Failure flags of the two independent sections.
  protected readonly historyError = signal(false);
  protected readonly commentsError = signal(false);
  // A status change is in flight / why it failed.
  protected readonly statusPending = signal(false);
  protected readonly statusError = signal<string | null>(null);
  // A comment is being posted / why it failed.
  protected readonly posting = signal(false);
  protected readonly commentError = signal<string | null>(null);

  // Comment length limit, shown in the counter.
  protected readonly commentMax = TASK_LIMITS.commentMax;
  // The comment form has a single field, "body": required, not blank, at most 2000 characters.
  protected readonly commentForm = new FormGroup({
    body: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, notBlank, maxTrimmedLength(TASK_LIMITS.commentMax)],
    }),
  });
  // Helpers for the template (error text, character count).
  protected readonly error = controlError;
  protected readonly length = trimmedLength;

  /** True once something the list shows (status) changed. */
  private changed = false;

  // Start loading as soon as the dialog opens.
  ngOnInit(): void {
    this.load();
  }

  // Close and tell the page whether it needs to refresh its list.
  protected close(): void {
    this.dialogRef.close(this.changed);
  }

  // Sends a status change chosen in the dropdown.
  protected changeStatus(status: TaskStatus): void {
    const task = this.task();
    // Nothing to change without a loaded task.
    if (!task) {
      return;
    }
    this.statusPending.set(true);
    this.statusError.set(null);
    this.taskApi
      // Sends the version we have, so a concurrent change is detected (409).
      .changeStatus(task.id, status, task.version)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (updated) => {
          // Remember that the list behind this dialog is now outdated.
          this.changed = true;
          // The server returns the updated task (with the new version and allowed moves).
          this.task.set(updated);
          this.statusPending.set(false);
          // A new history line exists now.
          this.loadHistory();
        },
        error: (error: unknown) => {
          const problem = toProblem(error);
          this.statusPending.set(false);
          // Deleted meanwhile.
          if (problem.status === 404) {
            this.markGone();
            // Stale version or a move that is no longer allowed: explain and reload fresh data.
          } else if (problem.status === 409) {
            this.statusError.set(
              isProblemKind(problem, 'concurrent-modification')
                ? STATUS_CONFLICT_MESSAGE
                : problemMessage(problem),
            );
            this.changed = true;
            this.load();
          }
          // Other errors were already announced by the global error interceptor.
        },
      });
  }

  // Posts the comment typed in the form.
  protected addComment(): void {
    const task = this.task();
    // Make validation messages visible.
    this.commentForm.markAllAsTouched();
    // Ignore if there is no task, the form is invalid or a post is already running.
    if (!task || this.commentForm.invalid || this.posting()) {
      return;
    }
    this.posting.set(true);
    this.commentError.set(null);
    this.commentApi
      // The text is trimmed before sending, as the backend would do anyway.
      .add(task.id, this.commentForm.getRawValue().body.trim())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (comment) => {
          // Append the new comment to the list without reloading it (a new array, so the signal notices).
          this.comments.update((list) => [...list, comment]);
          // Empty the field and clear its validation state.
          this.commentForm.reset();
          this.posting.set(false);
        },
        error: (error: unknown) => {
          const problem = toProblem(error);
          this.posting.set(false);
          // 400: show the server's field message next to the field.
          if (problem.status === 400) {
            const unmatched = applyProblemToForm(this.commentForm, problem);
            this.commentError.set(unmatched.length > 0 ? unmatched.join(' ') : null);
          } else {
            this.commentError.set('The comment could not be added.');
          }
        },
      });
  }

  /**
   * Loads the task first; history and comments follow independently, so a failure in either
   * section (e.g. an endpoint that is unavailable) never hides the task or marks it as gone.
   * Only a 404 on the task itself means the task is gone.
   */
  protected load(): void {
    const id = this.data.taskId;
    // Reset the state before every (re)load.
    this.loading.set(true);
    this.loadError.set(null);
    this.taskApi
      .get(id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (task) => {
          this.task.set(task);
          this.loading.set(false);
          // Start both sections now; they run independently of each other.
          this.loadHistory();
          this.loadComments();
        },
        error: (error: unknown) => {
          this.loading.set(false);
          // 404: deleted, or (for an assignee) no longer theirs.
          if (toProblem(error).status === 404) {
            this.markGone();
          } else {
            this.loadError.set('The task details could not be loaded.');
          }
        },
      });
  }

  // Fetches the status history (also called by the retry button).
  protected loadHistory(): void {
    this.historyError.set(false);
    this.historyApi
      .list(this.data.taskId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (history) => this.history.set(history),
        error: () => this.historyError.set(true),
      });
  }

  // Fetches the comments (also called by the retry button).
  protected loadComments(): void {
    this.commentsError.set(false);
    this.commentApi
      .list(this.data.taskId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (comments) => this.comments.set(comments),
        error: () => this.commentsError.set(true),
      });
  }

  // The task disappeared: hide its data, explain, and make sure the list refreshes after closing.
  private markGone(): void {
    this.changed = true;
    this.gone.set(true);
    this.task.set(null);
    this.loadError.set('This task no longer exists or is no longer assigned to you.');
  }
}
