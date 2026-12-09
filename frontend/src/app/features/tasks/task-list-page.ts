import { ChangeDetectionStrategy, Component } from '@angular/core';
import { Header } from '../../shared/header/header';

/** The single routed page (FR-05): task list with every other interaction in dialogs. */
@Component({
  selector: 'app-task-list-page',
  imports: [Header],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-header />
    <main class="page"><h1>Tasks</h1></main>
  `,
  styles: `
    .page {
      padding: 16px 24px;
    }
  `,
})
export class TaskListPage {}
