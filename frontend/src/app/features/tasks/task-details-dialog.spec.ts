// Angular HTTP client and interceptors: provideHttpClient.
import { provideHttpClient } from '@angular/common/http';
// Angular fake HTTP backend for tests: HttpTestingController, provideHttpClientTesting.
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
// Angular test helpers (TestBed and friends): ComponentFixture, TestBed.
import { ComponentFixture, TestBed } from '@angular/core/testing';
// Angular Material dialogs: MAT_DIALOG_DATA, MatDialogRef.
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
// By.directive finds a child component inside a fixture.
import { By } from '@angular/platform-browser';
// Our own code from ../../core/api/models: StatusHistoryEntry, TaskComment.
import { StatusHistoryEntry, TaskComment } from '../../core/api/models';
// Our own code from ../../../testing/fixtures: ALICE, BOB, aTaskDetails.
import { ALICE, BOB, aTaskDetails } from '../../../testing/fixtures';
// Our own code from ./status-select: StatusSelect.
import { StatusSelect } from './status-select';
// Our own code from ./task-details-dialog: TaskDetailsDialog.
import { TaskDetailsDialog } from './task-details-dialog';

describe('TaskDetailsDialog', () => {
  // Component, fake HTTP server, its HTML, and a spy standing in for the dialog reference.
  let fixture: ComponentFixture<TaskDetailsDialog>;
  let controller: HttpTestingController;
  let element: HTMLElement;
  const dialogRef = { close: vi.fn() };

  // Sample history: creation by Alice, then a move by Bob.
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
  // Sample comment thread with one comment.
  const comments: TaskComment[] = [
    { id: 3, author: BOB, body: 'Waiting for the logo files.', createdAt: '2026-12-09T12:00:00Z' },
  ];

  // Opens the dialog for task 5 with fake HTTP and a fake dialog reference; the requests stay pending.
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

  // Answers the three startup requests (task, history, comments) with sample data.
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

  // Finds a button by its visible text.
  function button(text: string): HTMLButtonElement {
    return [...element.querySelectorAll('button')].find(
      (b) => b.textContent?.trim() === text,
    ) as HTMLButtonElement;
  }

  // No request may be left unanswered or unexpected.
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
    // Collapse whitespace so the assertions do not depend on template formatting.
    const timeline = [...element.querySelectorAll('.timeline li')].map((li) =>
      li.textContent?.replace(/\s+/g, ' ').trim(),
    );
    // The first entry is the creation, the second a real transition.
    expect(timeline[0]).toContain('Created as To do by Alice Anderson');
    expect(timeline[1]).toContain('To do → In progress by Bob Brown');
    expect(text).toContain('Waiting for the logo files.');
  });

  it('changes the status from the details and reloads the history', async () => {
    await open();
    await loadAll();

    // Find the status dropdown component and pretend the user picked DONE.
    const select = fixture.debugElement.query(By.directive(StatusSelect))
      .componentInstance as StatusSelect;
    expect(select.allowedTransitions()).toEqual(['DONE', 'BLOCKED']);
    select.statusChange.emit('DONE');

    // The PATCH carries the version the dialog loaded (3).
    const patch = controller.expectOne({ method: 'PATCH', url: '/api/tasks/5/status' });
    expect(patch.request.body).toEqual({ status: 'DONE', version: 3 });
    patch.flush(aTaskDetails({ id: 5, status: 'DONE', allowedTransitions: [] }));
    // A new history line is fetched after the change.
    controller.expectOne('/api/tasks/5/history').flush(history);
    await fixture.whenStable();

    // Closing reports "changed" so the list refreshes.
    button('Close').click();
    expect(dialogRef.close).toHaveBeenCalledWith(true);
  });

  it('shows a clear message on a stale-version 409 and reloads the task', async () => {
    await open();
    await loadAll();
    const select = fixture.debugElement.query(By.directive(StatusSelect))
      .componentInstance as StatusSelect;

    select.statusChange.emit('DONE');
    // The server says someone else changed the task first (409 concurrent-modification).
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
    // The dialog reloads everything, now at version 4.
    controller.expectOne('/api/tasks/5').flush(aTaskDetails({ id: 5, version: 4 }));
    controller.expectOne('/api/tasks/5/history').flush(history);
    controller.expectOne('/api/tasks/5/comments').flush(comments);
  });

  it('adds a trimmed comment and appends it to the thread', async () => {
    await open();
    await loadAll();
    const form = fixture.componentInstance['commentForm'];

    // Type text with spaces around it and press the button.
    form.controls.body.setValue('  Logo received.  ');
    button('Add comment').click();

    const post = controller.expectOne({ method: 'POST', url: '/api/tasks/5/comments' });
    // The text is trimmed before sending.
    expect(post.request.body).toEqual({ body: 'Logo received.' });
    post.flush({ id: 4, author: ALICE, body: 'Logo received.', createdAt: '2026-12-09T13:00:00Z' });
    await fixture.whenStable();

    // The thread now has two comments and the field is empty again.
    expect(element.querySelectorAll('.comments li').length).toBe(2);
    expect(form.controls.body.value).toBe('');
  });

  it('validates the comment before sending', async () => {
    await open();
    await loadAll();
    const form = fixture.componentInstance['commentForm'];

    // Only spaces: the form shows an error and nothing is sent.
    form.controls.body.setValue('   ');
    button('Add comment').click();
    await fixture.whenStable();
    expect(element.textContent).toContain('Comment is required.');

    // One character over the 2000 limit is invalid too.
    form.controls.body.setValue('x'.repeat(2001));
    expect(form.controls.body.hasError('maxlength')).toBe(true);
    // expectNone: no POST request was made.
    controller.expectNone('/api/tasks/5/comments');
  });

  it('explains when the task is no longer visible (404)', async () => {
    await open();

    // The task itself is gone (deleted, or no longer visible to this user).
    controller
      .expectOne('/api/tasks/5')
      .flush({ status: 404 }, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();
    // History and comments are not even requested.
    controller.expectNone('/api/tasks/5/history');
    controller.expectNone('/api/tasks/5/comments');

    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'This task no longer exists',
    );
    // The list must refresh so the vanished row disappears.
    button('Close').click();
    expect(dialogRef.close).toHaveBeenCalledWith(true);
  });

  it('reports that nothing changed when closed after reading', async () => {
    await open();
    await loadAll();

    // Only looked: no reason to reload the list.
    button('Close').click();

    expect(dialogRef.close).toHaveBeenCalledWith(false);
  });

  describe('section errors', () => {
    // Answers only the task request.
    function flushTask(): void {
      controller.expectOne('/api/tasks/5').flush(aTaskDetails({ id: 5, title: 'Deck' }));
    }

    it('keeps the task visible when history and comments fail, and retries each', async () => {
      await open();
      // The task loads fine, but the two sections fail on their own.
      flushTask();
      controller
        .expectOne('/api/tasks/5/history')
        .flush({ status: 404 }, { status: 404, statusText: 'Not Found' });
      controller
        .expectOne('/api/tasks/5/comments')
        .flush({ status: 500 }, { status: 500, statusText: 'Server Error' });
      await fixture.whenStable();

      expect(element.querySelector('h2')?.textContent).toBe('Deck');
      // A section failure must not be mistaken for a deleted task.
      expect(element.textContent).not.toContain('no longer exists');
      expect(element.textContent).toContain('The status history could not be loaded.');
      expect(element.textContent).toContain('The comments could not be loaded.');

      // Each section has its own retry button.
      button('Retry history').click();
      controller.expectOne('/api/tasks/5/history').flush(history);
      button('Retry comments').click();
      controller.expectOne('/api/tasks/5/comments').flush(comments);
      await fixture.whenStable();

      expect(element.querySelectorAll('.timeline li').length).toBe(2);
      expect(element.querySelectorAll('.comments li').length).toBe(1);
      // Both errors are gone after the retries succeeded.
      expect(element.querySelectorAll('[role="alert"]').length).toBe(0);
    });

    it('offers a retry when the task itself fails with a server error', async () => {
      await open();
      controller
        .expectOne('/api/tasks/5')
        .flush({ status: 500 }, { status: 500, statusText: 'Server Error' });
      await fixture.whenStable();

      expect(element.textContent).toContain('The task details could not be loaded.');
      // Retrying reloads all three resources.
      button('Try again').click();
      await loadAll();

      expect(element.querySelector('h2')?.textContent).toBe('Deck');
    });
  });
});
