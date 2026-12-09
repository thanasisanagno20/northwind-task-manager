import { ChangeDetectionStrategy, Component } from '@angular/core';

/** The single routed page (FR-05): task list with every other interaction in dialogs. */
@Component({
  selector: 'app-task-list-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<main class="page"><h1>Tasks</h1></main>`,
  styles: `
    .page {
      padding: 16px 24px;
    }
  `,
})
export class TaskListPage {}
