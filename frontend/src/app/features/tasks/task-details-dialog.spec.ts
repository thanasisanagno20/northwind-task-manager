import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { By } from '@angular/platform-browser';
import { StatusHistoryEntry, TaskComment } from '../../core/api/models';
import { ALICE, BOB, aTaskDetails } from '../../../testing/fixtures';
import { StatusSelect } from './status-select';
import { TaskDetailsDialog } from './task-details-dialog';

describe('TaskDetailsDialog', () => {
  let fixture: ComponentFixture<TaskDetailsDialog>;
  let controller: HttpTestingController;
  let element: HTMLElement;
  const dialogRef = { close: vi.fn() };

  const history: StatusHistoryEntry[] = [
    {
      id: 1,
      fromStatus: null,
      toStatus: 'TODO',
      changedBy: ALICE,
      changedAt: '2026-12-09T10:15:00Z',
    },
    {
      id: 2,
      fromStatus: 'TODO',
      toStatus: 'IN_PROGRESS',
      changedBy: BOB,
      changedAt: '2026-12-09T11:00:00Z',
    },
  ];
  const comments: TaskComment[] = [
    { id: 3, author: BOB, body: 'Waiting for the logo files.', createdAt: '2026-12-09T12:00:00Z' },
  ];

  async function open(): Promise<void> {
    dialogRef.close.mockReset();
    await TestBed.configureTestingModule({
      imports: [TaskDetailsDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MAT_DIALOG_DATA, useValue: { taskId: 5 } },
        { provide: MatDialogRef, useValue: dialogRef },
      ],
    }).compileComponents();
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(TaskDetailsDialog);
    element = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
  }

  async function loadAll(): Promise<void> {
    controller.expectOne('/api/tasks/5').flush(
      aTaskDetails({
        id: 5,
        title: 'Deck',
        status: 'IN_PROGRESS',
        overdue: true,
        allowedTransitions: ['DONE', 'BLOCKED'],
      }),
    );
    controller.expectOne('/api/tasks/5/history').flush(history);
    controller.expectOne('/api/tasks/5/comments').flush(comments);
    await fixture.whenStable();
  }

  function button(text: string): HTMLButtonElement {
    return [...element.querySelectorAll('button')].find(
      (b) => b.textContent?.trim() === text,
    ) as HTMLButtonElement;
  }

  afterEach(() => controller.verify());

  it('shows the task, its history and its comments', async () => {
    await open();
    await loadAll();

    const text = element.textContent ?? '';
    expect(element.querySelector('h2')?.textContent).toBe('Deck');
    expect(text).toContain('Slides for Friday.');
    expect(text).toContain('Overdue');
    expect(text).toContain('Bob Brown');
    expect(text).toContain('Alice Anderson');
    const timeline = [...element.querySelectorAll('.timeline li')].map((li) =>
      li.textContent?.replace(/\s+/g, ' ').trim(),
    );
    expect(timeline[0]).toContain('Created as To do by Alice Anderson');
    expect(timeline[1]).toContain('To do → In progress by Bob Brown');
    expect(text).toContain('Waiting for the logo files.');
  });

  it('changes the status from the details and reloads the history', async () => {
    await open();
    await loadAll();

    const select = fixture.debugElement.query(By.directive(StatusSelect))
      .componentInstance as StatusSelect;
    expect(select.allowedTransitions()).toEqual(['DONE', 'BLOCKED']);
    select.statusChange.emit('DONE');

    const patch = controller.expectOne({ method: 'PATCH', url: '/api/tasks/5/status' });
    expect(patch.request.body).toEqual({ status: 'DONE', version: 3 });
    patch.flush(aTaskDetails({ id: 5, status: 'DONE', allowedTransitions: [] }));
    controller.expectOne('/api/tasks/5/history').flush(history);
    await fixture.whenStable();

    button('Close').click();
    expect(dialogRef.close).toHaveBeenCalledWith(true);
  });

  it('shows a clear message on a stale-version 409 and reloads the task', async () => {
    await open();
    await loadAll();
    const select = fixture.debugElement.query(By.directive(StatusSelect))
      .componentInstance as StatusSelect;

    select.statusChange.emit('DONE');
    controller.expectOne({ method: 'PATCH', url: '/api/tasks/5/status' }).flush(
      {
        type: 'https://northwind.example/problems/concurrent-modification',
        status: 409,
        detail: 'Task 5 was modified by someone else. Reload it and try again.',
      },
      { status: 409, statusText: 'Conflict' },
    );
    await fixture.whenStable();

    expect(fixture.nativeElement.textContent).toContain(
      'Someone else changed this task. The list was reloaded.',
    );
    controller.expectOne('/api/tasks/5').flush(aTaskDetails({ id: 5, version: 4 }));
    controller.expectOne('/api/tasks/5/history').flush(history);
    controller.expectOne('/api/tasks/5/comments').flush(comments);
  });

  it('adds a trimmed comment and appends it to the thread', async () => {
    await open();
    await loadAll();
    const form = fixture.componentInstance['commentForm'];

    form.controls.body.setValue('  Logo received.  ');
    button('Add comment').click();

    const post = controller.expectOne({ method: 'POST', url: '/api/tasks/5/comments' });
    expect(post.request.body).toEqual({ body: 'Logo received.' });
    post.flush({ id: 4, author: ALICE, body: 'Logo received.', createdAt: '2026-12-09T13:00:00Z' });
    await fixture.whenStable();

    expect(element.querySelectorAll('.comments li').length).toBe(2);
    expect(form.controls.body.value).toBe('');
  });

  it('validates the comment before sending', async () => {
    await open();
    await loadAll();
    const form = fixture.componentInstance['commentForm'];

    form.controls.body.setValue('   ');
    button('Add comment').click();
    await fixture.whenStable();
    expect(element.textContent).toContain('Comment is required.');

    form.controls.body.setValue('x'.repeat(2001));
    expect(form.controls.body.hasError('maxlength')).toBe(true);
    controller.expectNone('/api/tasks/5/comments');
  });

  it('explains when the task is no longer visible (404)', async () => {
    await open();

    controller
      .expectOne('/api/tasks/5')
      .flush({ status: 404 }, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();
    controller.expectNone('/api/tasks/5/history');
    controller.expectNone('/api/tasks/5/comments');

    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'This task no longer exists',
    );
    button('Close').click();
    expect(dialogRef.close).toHaveBeenCalledWith(true);
  });

  it('reports that nothing changed when closed after reading', async () => {
    await open();
    await loadAll();

    button('Close').click();

    expect(dialogRef.close).toHaveBeenCalledWith(false);
  });

  describe('section errors', () => {
    function flushTask(): void {
      controller.expectOne('/api/tasks/5').flush(aTaskDetails({ id: 5, title: 'Deck' }));
    }

    it('keeps the task visible when history and comments fail, and retries each', async () => {
      await open();
      flushTask();
      controller
        .expectOne('/api/tasks/5/history')
        .flush({ status: 404 }, { status: 404, statusText: 'Not Found' });
      controller
        .expectOne('/api/tasks/5/comments')
        .flush({ status: 500 }, { status: 500, statusText: 'Server Error' });
      await fixture.whenStable();

      expect(element.querySelector('h2')?.textContent).toBe('Deck');
      expect(element.textContent).not.toContain('no longer exists');
      expect(element.textContent).toContain('The status history could not be loaded.');
      expect(element.textContent).toContain('The comments could not be loaded.');

      button('Retry history').click();
      controller.expectOne('/api/tasks/5/history').flush(history);
      button('Retry comments').click();
      controller.expectOne('/api/tasks/5/comments').flush(comments);
      await fixture.whenStable();

      expect(element.querySelectorAll('.timeline li').length).toBe(2);
      expect(element.querySelectorAll('.comments li').length).toBe(1);
      expect(element.querySelectorAll('[role="alert"]').length).toBe(0);
    });

    it('offers a retry when the task itself fails with a server error', async () => {
      await open();
      controller
        .expectOne('/api/tasks/5')
        .flush({ status: 500 }, { status: 500, statusText: 'Server Error' });
      await fixture.whenStable();

      expect(element.textContent).toContain('The task details could not be loaded.');
      button('Try again').click();
      await loadAll();

      expect(element.querySelector('h2')?.textContent).toBe('Deck');
    });
  });
});
