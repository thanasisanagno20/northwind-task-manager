import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  computed,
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
import { MatSelectModule } from '@angular/material/select';
import { Observable } from 'rxjs';
import {
  CreateTaskRequest,
  PRIORITIES,
  Priority,
  TaskDetails,
  UserRef,
} from '../../core/api/models';
import {
  ProblemDetail,
  applyProblemToForm,
  isProblemKind,
  problemMessage,
  toProblem,
} from '../../core/api/problem-details';
import { TASK_LIMITS } from '../../core/api/task-limits';
import { TaskApi } from '../../core/api/task-api';
import { UserApi } from '../../core/api/user-api';
import { PriorityLabelPipe } from '../../shared/pipes/labels.pipe';
import {
  controlError,
  isoDate,
  maxTrimmedLength,
  notBlank,
  trimmedLength,
} from './task-form.validators';

/** Opens the dialog for a new task, or for editing the task with `taskId`. */
export interface TaskFormDialogData {
  readonly taskId?: number;
}

/**
 * Create / edit task dialog (FR-20, FR-22). Loads the assignee list (and, when editing, the
 * current task with its `version`), validates like the backend for quick feedback, and maps
 * server-side problems back onto the form: 400 field errors inline, 409 stale version with a
 * reload offer, 503 when Keycloak cannot list assignees. Closes with the saved task.
 */
@Component({
  selector: 'app-task-form-dialog',
  imports: [
    ReactiveFormsModule,
    MatDialogModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatProgressBarModule,
    PriorityLabelPipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './task-form-dialog.html',
  styleUrl: './task-form-dialog.scss',
})
export class TaskFormDialog implements OnInit {
  private readonly data = inject<TaskFormDialogData>(MAT_DIALOG_DATA);
  private readonly dialogRef = inject<MatDialogRef<TaskFormDialog, TaskDetails>>(MatDialogRef);
  private readonly taskApi = inject(TaskApi);
  private readonly userApi = inject(UserApi);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly isEdit = this.data.taskId !== undefined;
  protected readonly priorities: readonly Priority[] = PRIORITIES;
  protected readonly titleMax = TASK_LIMITS.titleMax;
  protected readonly descriptionMax = TASK_LIMITS.descriptionMax;

  protected readonly assignees = signal<readonly UserRef[]>([]);
  protected readonly assigneesUnavailable = signal(false);
  /** Assignee of the edited task, kept selectable even if the assignee list no longer has it. */
  private readonly currentAssignee = signal<UserRef | null>(null);
  protected readonly assigneeOptions = computed(() => {
    const list = this.assignees();
    const current = this.currentAssignee();
    return current && !list.some((a) => a.id === current.id) ? [current, ...list] : list;
  });
  protected readonly loadingTask = signal(false);
  protected readonly saving = signal(false);
  /** Message shown above the form (not tied to one field). */
  protected readonly formError = signal<string | null>(null);
  /** Set when the server reported a stale version: the user can reload the latest data. */
  protected readonly conflict = signal(false);
  /** Set when the task disappeared (404); only Cancel remains. */
  protected readonly gone = signal(false);
  /** Set when loading the task to edit failed for a reason other than 404; offers a retry. */
  protected readonly loadFailed = signal(false);
  private readonly version = signal<number | null>(null);

  protected readonly busy = computed(() => this.loadingTask() || this.saving());
  /**
   * Saving needs a loaded version in edit mode: without it the dialog must not save at all,
   * and it never falls back to creating a task.
   */
  protected readonly canSave = computed(
    () =>
      !this.busy() && !this.gone() && !this.conflict() && (!this.isEdit || this.version() !== null),
  );

  protected readonly form = new FormGroup({
    title: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, notBlank, maxTrimmedLength(TASK_LIMITS.titleMax)],
    }),
    description: new FormControl('', {
      nonNullable: true,
      validators: [maxTrimmedLength(TASK_LIMITS.descriptionMax)],
    }),
    priority: new FormControl<Priority>('MEDIUM', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    dueDate: new FormControl('', { nonNullable: true, validators: [Validators.required, isoDate] }),
    assigneeId: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
  });

  protected readonly error = controlError;
  protected readonly length = trimmedLength;

  ngOnInit(): void {
    this.loadAssignees();
    if (this.isEdit) {
      this.loadTask();
    }
  }

  /** Re-reads the task after a 409 or a failed load so the user edits the latest version. */
  protected reload(): void {
    this.conflict.set(false);
    this.loadFailed.set(false);
    this.formError.set(null);
    this.loadTask();
  }

  protected save(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || !this.canSave()) {
      return;
    }
    const request = this.toRequest();
    const taskId = this.data.taskId;
    const version = this.version();
    let save$: Observable<TaskDetails>;
    if (taskId === undefined) {
      save$ = this.taskApi.create(request);
    } else if (version !== null) {
      save$ = this.taskApi.update(taskId, { ...request, version });
    } else {
      return;
    }
    this.saving.set(true);
    this.formError.set(null);
    save$.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (task) => {
        this.saving.set(false);
        this.dialogRef.close(task);
      },
      error: (error: unknown) => {
        this.handleSaveError(toProblem(error));
        this.saving.set(false);
      },
    });
  }

  /** Trimmed values as the contract expects them; a blank description is sent as `null`. */
  private toRequest(): CreateTaskRequest {
    const value = this.form.getRawValue();
    const description = value.description.trim();
    return {
      title: value.title.trim(),
      description: description.length > 0 ? description : null,
      priority: value.priority,
      dueDate: value.dueDate,
      assigneeId: value.assigneeId,
    };
  }

  private handleSaveError(problem: ProblemDetail): void {
    if (problem.status === 400) {
      const unmatched = applyProblemToForm(this.form, problem);
      this.formError.set(
        unmatched.length > 0 ? unmatched.join(' ') : 'Please correct the highlighted fields.',
      );
    } else if (problem.status === 409 && isProblemKind(problem, 'concurrent-modification')) {
      this.conflict.set(true);
      this.formError.set(
        'Someone else changed this task while you were editing it. Reload to get the latest ' +
          'version; your unsaved changes will be replaced.',
      );
    } else if (problem.status === 404) {
      this.gone.set(true);
      this.formError.set('This task no longer exists.');
    } else if (problem.status === 503) {
      this.formError.set('The assignee list is unavailable right now. Please try again later.');
    } else if (problem.status >= 400 && problem.status < 500 && problem.status !== 403) {
      this.formError.set(problemMessage(problem));
    } else {
      // 401/403/network/5xx are announced by the global error interceptor.
      this.formError.set('The task could not be saved.');
    }
  }

  private loadAssignees(): void {
    this.userApi
      .assignees()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (assignees) => this.assignees.set(assignees),
        error: () => this.assigneesUnavailable.set(true),
      });
  }

  private loadTask(): void {
    const taskId = this.data.taskId;
    if (taskId === undefined) {
      return;
    }
    this.loadingTask.set(true);
    this.taskApi
      .get(taskId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (task) => {
          this.fill(task);
          this.loadingTask.set(false);
        },
        error: (error: unknown) => {
          const problem = toProblem(error);
          if (problem.status === 404) {
            this.gone.set(true);
            this.formError.set('This task no longer exists.');
          } else {
            this.loadFailed.set(true);
            this.formError.set('The task could not be loaded.');
          }
          this.loadingTask.set(false);
        },
      });
  }

  private fill(task: TaskDetails): void {
    this.version.set(task.version);
    this.form.reset({
      title: task.title,
      description: task.description ?? '',
      priority: task.priority,
      dueDate: task.dueDate,
      assigneeId: task.assignee.id,
    });
    this.currentAssignee.set(task.assignee);
  }
}
