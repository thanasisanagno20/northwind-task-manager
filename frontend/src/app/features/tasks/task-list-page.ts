import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { TaskSummary } from '../../core/api/models';
import { TaskApi } from '../../core/api/task-api';
import { AuthService } from '../../core/auth/auth.service';
import { Header } from '../../shared/header/header';
import { TaskTable } from './task-table';

/** The single routed page (FR-05): task list with every other interaction in dialogs. */
@Component({
  selector: 'app-task-list-page',
  imports: [Header, TaskTable, MatButtonModule, MatProgressBarModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-header />
    <main class="page">
      <div class="toolbar">
        <h1>{{ auth.isAssigner() ? 'All tasks' : 'My tasks' }}</h1>
      </div>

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
          {{ auth.isAssigner() ? 'No tasks found.' : 'No tasks are assigned to you yet.' }}
        </p>
      } @else if (tasks().length > 0) {
        <app-task-table [tasks]="tasks()" [isAssigner]="auth.isAssigner()" />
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
  private readonly destroyRef = inject(DestroyRef);

  protected readonly tasks = signal<readonly TaskSummary[]>([]);
  protected readonly loading = signal(false);
  protected readonly loadError = signal(false);

  ngOnInit(): void {
    this.reload();
  }

  /** Fetches the list again; rows keep the server's order. */
  reload(): void {
    this.loading.set(true);
    this.loadError.set(false);
    this.taskApi
      .list()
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
}
