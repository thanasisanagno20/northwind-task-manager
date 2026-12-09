import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { CommentApi } from '../../core/api/comment-api';
import { HistoryApi } from '../../core/api/history-api';
import { StatusHistoryEntry, TaskComment, TaskDetails, TaskStatus } from '../../core/api/models';
import {
  STATUS_CONFLICT_MESSAGE,
  applyProblemToForm,
  isProblemKind,
  problemMessage,
  toProblem,
} from '../../core/api/problem-details';
import { TASK_LIMITS } from '../../core/api/task-limits';
import { TaskApi } from '../../core/api/task-api';
import { OverdueBadge, PriorityBadge } from '../../shared/badges/badges';
import { DueDatePipe } from '../../shared/pipes/due-date.pipe';
import { StatusLabelPipe } from '../../shared/pipes/labels.pipe';
import { StatusSelect } from './status-select';
import { controlError, maxTrimmedLength, notBlank, trimmedLength } from './task-form.validators';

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
  templateUrl: './task-details-dialog.html',
  styleUrl: './task-details-dialog.scss',
})
export class TaskDetailsDialog implements OnInit {
  private readonly data = inject<TaskDetailsDialogData>(MAT_DIALOG_DATA);
  private readonly dialogRef = inject<MatDialogRef<TaskDetailsDialog, boolean>>(MatDialogRef);
  private readonly taskApi = inject(TaskApi);
  private readonly historyApi = inject(HistoryApi);
  private readonly commentApi = inject(CommentApi);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly task = signal<TaskDetails | null>(null);
  protected readonly history = signal<readonly StatusHistoryEntry[]>([]);
  protected readonly comments = signal<readonly TaskComment[]>([]);
  protected readonly loading = signal(true);
  protected readonly loadError = signal<string | null>(null);
  /** The task itself returned 404: deleted, or no longer visible to the caller. */
  protected readonly gone = signal(false);
  protected readonly historyError = signal(false);
  protected readonly commentsError = signal(false);
  protected readonly statusPending = signal(false);
  protected readonly statusError = signal<string | null>(null);
  protected readonly posting = signal(false);
  protected readonly commentError = signal<string | null>(null);

  protected readonly commentMax = TASK_LIMITS.commentMax;
  protected readonly commentForm = new FormGroup({
    body: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, notBlank, maxTrimmedLength(TASK_LIMITS.commentMax)],
    }),
  });
  protected readonly error = controlError;
  protected readonly length = trimmedLength;

  /** True once something the list shows (status) changed. */
  private changed = false;

  ngOnInit(): void {
    this.load();
  }

  protected close(): void {
    this.dialogRef.close(this.changed);
  }

  protected changeStatus(status: TaskStatus): void {
    const task = this.task();
    if (!task) {
      return;
    }
    this.statusPending.set(true);
    this.statusError.set(null);
    this.taskApi
      .changeStatus(task.id, status, task.version)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (updated) => {
          this.changed = true;
          this.task.set(updated);
          this.statusPending.set(false);
          this.loadHistory();
        },
        error: (error: unknown) => {
          const problem = toProblem(error);
          this.statusPending.set(false);
          if (problem.status === 404) {
            this.markGone();
          } else if (problem.status === 409) {
            this.statusError.set(
              isProblemKind(problem, 'concurrent-modification')
                ? STATUS_CONFLICT_MESSAGE
                : problemMessage(problem),
            );
            this.changed = true;
            this.load();
          }
        },
      });
  }

  protected addComment(): void {
    const task = this.task();
    this.commentForm.markAllAsTouched();
    if (!task || this.commentForm.invalid || this.posting()) {
      return;
    }
    this.posting.set(true);
    this.commentError.set(null);
    this.commentApi
      .add(task.id, this.commentForm.getRawValue().body.trim())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (comment) => {
          this.comments.update((list) => [...list, comment]);
          this.commentForm.reset();
          this.posting.set(false);
        },
        error: (error: unknown) => {
          const problem = toProblem(error);
          this.posting.set(false);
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
    this.loading.set(true);
    this.loadError.set(null);
    this.taskApi
      .get(id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (task) => {
          this.task.set(task);
          this.loading.set(false);
          this.loadHistory();
          this.loadComments();
        },
        error: (error: unknown) => {
          this.loading.set(false);
          if (toProblem(error).status === 404) {
            this.markGone();
          } else {
            this.loadError.set('The task details could not be loaded.');
          }
        },
      });
  }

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

  private markGone(): void {
    this.changed = true;
    this.gone.set(true);
    this.task.set(null);
    this.loadError.set('This task no longer exists or is no longer assigned to you.');
  }
}
