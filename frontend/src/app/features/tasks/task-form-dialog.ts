// Angular core: ChangeDetectionStrategy, Component, DestroyRef, OnInit, computed, inject, signal.
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
// Angular bridge between signals and RxJS: takeUntilDestroyed.
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
// Reactive forms: the form's structure and rules live in code (FormGroup/FormControl), not in the template.
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
// Angular Material buttons: MatButtonModule.
import { MatButtonModule } from '@angular/material/button';
// MatDialogRef lets the dialog close itself and return a value to whoever opened it.
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
// Angular Material form field wrapper: MatFormFieldModule.
import { MatFormFieldModule } from '@angular/material/form-field';
// Angular Material text input: MatInputModule.
import { MatInputModule } from '@angular/material/input';
// Angular Material progress bar: MatProgressBarModule.
import { MatProgressBarModule } from '@angular/material/progress-bar';
// Angular Material select (drop-down): MatSelectModule.
import { MatSelectModule } from '@angular/material/select';
// RxJS streams (Observables): Observable.
import { Observable } from 'rxjs';
// Our own code from ../../core/api/models: CreateTaskRequest, PRIORITIES, Priority, TaskDetails, UserRef.
import {
  CreateTaskRequest,
  PRIORITIES,
  Priority,
  TaskDetails,
  UserRef,
} from '../../core/api/models';
// Our own code from ../../core/api/problem-details: ProblemDetail, applyProblemToForm, isProblemKind, problemMessage, toProblem.
import {
  ProblemDetail,
  applyProblemToForm,
  isProblemKind,
  problemMessage,
  toProblem,
} from '../../core/api/problem-details';
// Our own code from ../../core/api/task-limits: TASK_LIMITS.
import { TASK_LIMITS } from '../../core/api/task-limits';
// Our own code from ../../core/api/task-api: TaskApi.
import { TaskApi } from '../../core/api/task-api';
// Our own code from ../../core/api/user-api: UserApi.
import { UserApi } from '../../core/api/user-api';
// Our own code from ../../shared/pipes/labels.pipe: PriorityLabelPipe.
import { PriorityLabelPipe } from '../../shared/pipes/labels.pipe';
// Our own code from ./task-form.validators: controlError, isoDate, maxTrimmedLength, notBlank, trimmedLength.
import {
  controlError,
  isoDate,
  maxTrimmedLength,
  notBlank,
  trimmedLength,
} from './task-form.validators';

/** Opens the dialog for a new task, or for editing the task with `taskId`. */
export interface TaskFormDialogData {
  // Present: edit this task. Absent: create a new one.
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
  // Template and styles live in their own files (this component is bigger than the others).
  templateUrl: './task-form-dialog.html',
  styleUrl: './task-form-dialog.scss',
})
export class TaskFormDialog implements OnInit {
  // Input passed by the page that opened the dialog.
  private readonly data = inject<TaskFormDialogData>(MAT_DIALOG_DATA);
  // Used to close the dialog and hand back the saved task.
  private readonly dialogRef = inject<MatDialogRef<TaskFormDialog, TaskDetails>>(MatDialogRef);
  private readonly taskApi = inject(TaskApi);
  private readonly userApi = inject(UserApi);
  private readonly destroyRef = inject(DestroyRef);

  // Edit mode or create mode.
  protected readonly isEdit = this.data.taskId !== undefined;
  // Options of the priority dropdown.
  protected readonly priorities: readonly Priority[] = PRIORITIES;
  // Character limits shown in the counters (same numbers as the backend).
  protected readonly titleMax = TASK_LIMITS.titleMax;
  protected readonly descriptionMax = TASK_LIMITS.descriptionMax;

  // People who can be assigned (loaded from the API).
  protected readonly assignees = signal<readonly UserRef[]>([]);
  // True if that list could not be loaded.
  protected readonly assigneesUnavailable = signal(false);
  /** Assignee of the edited task, kept selectable even if the assignee list no longer has it. */
  private readonly currentAssignee = signal<UserRef | null>(null);
  // Dropdown options: the loaded list, plus the task's current assignee if the list lacks them.
  protected readonly assigneeOptions = computed(() => {
    const list = this.assignees();
    const current = this.currentAssignee();
    return current && !list.some((a) => a.id === current.id) ? [current, ...list] : list;
  });
  // True while the task to edit is being fetched.
  protected readonly loadingTask = signal(false);
  // True while Save is in flight.
  protected readonly saving = signal(false);
  /** Message shown above the form (not tied to one field). */
  protected readonly formError = signal<string | null>(null);
  /** Set when the server reported a stale version: the user can reload the latest data. */
  protected readonly conflict = signal(false);
  /** Set when the task disappeared (404); only Cancel remains. */
  protected readonly gone = signal(false);
  /** Set when loading the task to edit failed for a reason other than 404; offers a retry. */
  protected readonly loadFailed = signal(false);
  // The version of the task as loaded; sent back on save so the server can detect concurrent edits.
  private readonly version = signal<number | null>(null);

  // Anything in flight: used to show the progress bar and block Save.
  protected readonly busy = computed(() => this.loadingTask() || this.saving());
  /**
   * Saving needs a loaded version in edit mode: without it the dialog must not save at all,
   * and it never falls back to creating a task.
   */
  protected readonly canSave = computed(
    () =>
      !this.busy() && !this.gone() && !this.conflict() && (!this.isEdit || this.version() !== null),
  );

  // The form model. nonNullable: true means reset() returns to '' instead of null.
  protected readonly form = new FormGroup({
    // Required, not only spaces, at most 200 characters after trimming (mirrors the backend).
    title: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, notBlank, maxTrimmedLength(TASK_LIMITS.titleMax)],
    }),
    // Optional, at most 5000 characters.
    description: new FormControl('', {
      nonNullable: true,
      validators: [maxTrimmedLength(TASK_LIMITS.descriptionMax)],
    }),
    // Defaults to MEDIUM.
    priority: new FormControl<Priority>('MEDIUM', {
      nonNullable: true,
      validators: [Validators.required],
    }),
    // A real YYYY-MM-DD date.
    dueDate: new FormControl('', { nonNullable: true, validators: [Validators.required, isoDate] }),
    // The chosen assignee's id.
    assigneeId: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
  });

  // Helper functions exposed to the template (error message of a control, character count).
  protected readonly error = controlError;
  protected readonly length = trimmedLength;

  // Runs when the dialog opens: always load the assignees; in edit mode also load the task.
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
    // Mark every field as touched so all validation messages become visible.
    this.form.markAllAsTouched();
    // Do nothing if the form is invalid or saving is currently not allowed.
    if (this.form.invalid || !this.canSave()) {
      return;
    }
    const request = this.toRequest();
    const taskId = this.data.taskId;
    const version = this.version();
    // The request to send, chosen by mode (an Observable is not sent until someone subscribes).
    let save$: Observable<TaskDetails>;
    if (taskId === undefined) {
      // Create mode.
      save$ = this.taskApi.create(request);
    } else if (version !== null) {
      // Edit mode: include the version we loaded.
      save$ = this.taskApi.update(taskId, { ...request, version });
    } else {
      // Edit mode without a loaded version: never fall back to creating a task.
      return;
    }
    this.saving.set(true);
    this.formError.set(null);
    save$.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (task) => {
        this.saving.set(false);
        // Closing with the saved task tells the page to show a success message and reload.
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
    // getRawValue includes every control, even disabled ones.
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

  // Translates a failed save into something the user can act on.
  private handleSaveError(problem: ProblemDetail): void {
    // 400: the server found invalid fields; show each message next to its field.
    if (problem.status === 400) {
      const unmatched = applyProblemToForm(this.form, problem);
      this.formError.set(
        unmatched.length > 0 ? unmatched.join(' ') : 'Please correct the highlighted fields.',
      );
      // 409 concurrent-modification: someone saved a newer version first; offer to reload.
    } else if (problem.status === 409 && isProblemKind(problem, 'concurrent-modification')) {
      this.conflict.set(true);
      this.formError.set(
        'Someone else changed this task while you were editing it. Reload to get the latest ' +
          'version; your unsaved changes will be replaced.',
      );
      // 404: the task was deleted meanwhile.
    } else if (problem.status === 404) {
      this.gone.set(true);
      this.formError.set('This task no longer exists.');
      // 503: Keycloak could not confirm the assignee.
    } else if (problem.status === 503) {
      this.formError.set('The assignee list is unavailable right now. Please try again later.');
      // Other client errors: show the server's explanation (403 was already announced globally).
    } else if (problem.status >= 400 && problem.status < 500 && problem.status !== 403) {
      this.formError.set(problemMessage(problem));
    } else {
      // 401/403/network/5xx are announced by the global error interceptor.
      this.formError.set('The task could not be saved.');
    }
  }

  // Loads the assignee dropdown options.
  private loadAssignees(): void {
    this.userApi
      .assignees()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (assignees) => this.assignees.set(assignees),
        error: () => this.assigneesUnavailable.set(true),
      });
  }

  // Loads the task being edited (and its current version).
  private loadTask(): void {
    const taskId = this.data.taskId;
    // Nothing to load in create mode.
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
          // 404 means it is gone for good; anything else may work on retry.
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

  // Copies a loaded task into the form and remembers its version.
  private fill(task: TaskDetails): void {
    this.version.set(task.version);
    // reset() sets all values at once and clears the touched/dirty state.
    this.form.reset({
      title: task.title,
      description: task.description ?? '',
      priority: task.priority,
      dueDate: task.dueDate,
      assigneeId: task.assignee.id,
    });
    // Remember the assignee so the dropdown can show them even if they are not in the loaded list.
    this.currentAssignee.set(task.assignee);
  }
}
