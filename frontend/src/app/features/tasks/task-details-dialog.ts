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
import { forkJoin } from 'rxjs';
import { CommentApi } from '../../core/api/comment-api';
import { HistoryApi } from '../../core/api/history-api';
import { StatusHistoryEntry, TaskComment, TaskDetails, TaskStatus } from '../../core/api/models';
import { applyProblemToForm, problemMessage, toProblem } from '../../core/api/problem-details';
import { TaskApi } from '../../core/api/task-api';
import { OverdueBadge, PriorityBadge } from '../../shared/badges/badges';
import { DueDatePipe } from '../../shared/pipes/due-date.pipe';
import { StatusLabelPipe } from '../../shared/pipes/labels.pipe';
import { StatusSelect } from './status-select';
import { controlError, maxTrimmedLength, notBlank } from './task-form.validators';

export interface TaskDetailsDialogData {
  readonly taskId: number;
}

export const COMMENT_MAX = 2000;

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
  protected readonly statusPending = signal(false);
  protected readonly statusError = signal<string | null>(null);
  protected readonly posting = signal(false);
  protected readonly commentError = signal<string | null>(null);

  protected readonly commentMax = COMMENT_MAX;
  protected readonly commentForm = new FormGroup({
    body: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, notBlank, maxTrimmedLength(COMMENT_MAX)],
    }),
  });
  protected readonly error = controlError;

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
      .changeStatus(task.id, status)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (updated) => {
          this.changed = true;
          this.task.set(updated);
          this.statusPending.set(false);
          this.reloadHistory(updated.id);
        },
        error: (error: unknown) => {
          const problem = toProblem(error);
          this.statusPending.set(false);
          if (problem.status === 404) {
            this.markGone();
          } else if (problem.status === 409) {
            this.statusError.set(problemMessage(problem));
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
          if (problem.status === 404) {
            this.markGone();
          } else if (problem.status === 400) {
            const unmatched = applyProblemToForm(this.commentForm, problem);
            this.commentError.set(unmatched.length > 0 ? unmatched.join(' ') : null);
          } else {
            this.commentError.set('The comment could not be added.');
          }
        },
      });
  }

  private load(): void {
    const id = this.data.taskId;
    this.loading.set(true);
    this.loadError.set(null);
    forkJoin({
      task: this.taskApi.get(id),
      history: this.historyApi.list(id),
      comments: this.commentApi.list(id),
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ task, history, comments }) => {
          this.task.set(task);
          this.history.set(history);
          this.comments.set(comments);
          this.loading.set(false);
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

  private reloadHistory(id: number): void {
    this.historyApi
      .list(id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({ next: (history) => this.history.set(history), error: () => undefined });
  }

  private markGone(): void {
    this.changed = true;
    this.task.set(null);
    this.loadError.set('This task no longer exists or is no longer assigned to you.');
  }
}
