import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { By } from '@angular/platform-browser';
// of(x) makes an Observable that immediately emits x: used for fake dialog results.
import { of } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { Notifier } from '../../core/notifications/notifier';
import { Role } from '../../core/auth/auth.models';
import { BOB, CAROL, aTask, aTaskDetails, fakeAuth } from '../../../testing/fixtures';
import { TaskFilters } from './task-filters';
import { TaskFormDialog } from './task-form-dialog';
import { ConfirmDialog } from './confirm-dialog';
import { TaskDetailsDialog } from './task-details-dialog';
import { TaskListPage } from './task-list-page';
import { TaskTable } from './task-table';

describe('TaskListPage', () => {
  // The page under test and the fake HTTP server.
  let fixture: ComponentFixture<TaskListPage>;
  let controller: HttpTestingController;

  // Fake dialog service and fake notifier: spies, so no real dialog or toast appears.
  const dialog = { open: vi.fn() };
  const notifier = { info: vi.fn(), error: vi.fn() };

  /** Renders the page; for assigners it also answers the assignee-list request. */
  async function render(role: Role = 'ASSIGNER', flushAssignees = true): Promise<HTMLElement> {
    // Clear the spies from earlier tests.
    dialog.open.mockReset();
    notifier.info.mockReset();
    notifier.error.mockReset();
    await TestBed.configureTestingModule({
      imports: [TaskListPage],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        // A fake signed-in user with the requested role.
        { provide: AuthService, useValue: fakeAuth(role) },
        { provide: MatDialog, useValue: dialog },
        { provide: Notifier, useValue: notifier },
      ],
    }).compileComponents();
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(TaskListPage);
    await fixture.whenStable();
    if (role === 'ASSIGNER' && flushAssignees) {
      controller.expectOne('/api/users/assignees').flush([BOB, CAROL]);
      await fixture.whenStable();
    }
    return fixture.nativeElement as HTMLElement;
  }

  // No request may be left unanswered or unexpected.
  afterEach(() => controller.verify());

  it('shows a loading indicator, then the rows', async () => {
    const element = await render();
    // The list request is still pending: the loading bar is visible.
    expect(element.querySelector('mat-progress-bar')).not.toBeNull();

    // Answer it with two tasks.
    controller.expectOne('/api/tasks').flush([aTask({ id: 1 }), aTask({ id: 2 })]);
    await fixture.whenStable();

    expect(element.querySelector('mat-progress-bar')).toBeNull();
    expect(element.querySelectorAll('tr[data-task-id]').length).toBe(2);
  });

  it('shows an empty state', async () => {
    // An assignee with no tasks.
    const element = await render('ASSIGNEE');

    controller.expectOne('/api/tasks').flush([]);
    await fixture.whenStable();

    expect(element.textContent).toContain('No tasks are assigned to you yet.');
    expect(element.querySelector('h1')?.textContent).toContain('My tasks');
  });

  it('shows an error state with retry', async () => {
    const element = await render();

    controller
      .expectOne('/api/tasks')
      .flush({ status: 500 }, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();

    const alert = element.querySelector('[role="alert"]');
    expect(alert?.textContent).toContain('The tasks could not be loaded.');

    // Click "Try again": a second request goes out and succeeds.
    alert?.querySelector('button')?.click();
    controller.expectOne('/api/tasks').flush([aTask()]);
    await fixture.whenStable();
    expect(element.querySelector('[role="alert"]')).toBeNull();
  });

  describe('filters', () => {
    // The filter component inside the page.
    function filters(): TaskFilters {
      return fixture.debugElement.query(By.directive(TaskFilters)).componentInstance;
    }

    it('are shown to assigners with the assignee list', async () => {
      await render('ASSIGNER');
      controller.expectOne('/api/tasks').flush([]);
      await fixture.whenStable();

      expect(filters()).toBeTruthy();
      expect(filters().assignees()).toEqual([BOB, CAROL]);
    });

    it('send status and assigneeId as query parameters', async () => {
      await render('ASSIGNER');
      controller.expectOne('/api/tasks').flush([aTask()]);
      await fixture.whenStable();

      // Pretend the user picked both filters: the page must ask the server to filter.
      filters().filterChange.emit({ status: 'IN_PROGRESS', assigneeId: BOB.id });
      const filtered = controller.expectOne((r) => r.url === '/api/tasks');
      expect(filtered.request.params.get('status')).toBe('IN_PROGRESS');
      expect(filtered.request.params.get('assigneeId')).toBe(BOB.id);
      filtered.flush([]);
      await fixture.whenStable();
      expect(fixture.nativeElement.textContent).toContain('No tasks match the selected filters.');

      // "Clear filters": the next request has no query parameters.
      filters().filterChange.emit({});
      const cleared = controller.expectOne('/api/tasks');
      expect(cleared.request.params.keys()).toEqual([]);
      cleared.flush([]);
    });

    it('mark the assignee filter unavailable when the list fails (503)', async () => {
      // false = do not answer the assignee request automatically; here it fails with 503.
      await render('ASSIGNER', false);
      controller
        .expectOne('/api/users/assignees')
        .flush(
          { type: 'https://northwind.example/problems/keycloak-unavailable', status: 503 },
          { status: 503, statusText: 'Service Unavailable' },
        );
      controller.expectOne('/api/tasks').flush([]);
      await fixture.whenStable();

      expect(filters().assigneesUnavailable()).toBe(true);
    });

    it('are hidden from assignees, who never request the assignee list', async () => {
      const element = await render('ASSIGNEE');
      controller.expectOne('/api/tasks').flush([aTask()]);
      await fixture.whenStable();

      // Assignees see no filters and never call the assigner-only user list.
      expect(element.querySelector('app-task-filters')).toBeNull();
      controller.expectNone('/api/users/assignees');
    });
  });

  describe('create and edit', () => {
    // Finds a button by its visible text (undefined when absent).
    function button(element: HTMLElement, text: string): HTMLButtonElement | undefined {
      return [...element.querySelectorAll('button')].find((b) => b.textContent?.trim() === text);
    }

    it('lets assigners open the create dialog and reloads after saving', async () => {
      const element = await render('ASSIGNER');
      controller.expectOne('/api/tasks').flush([]);
      await fixture.whenStable();
      // The fake dialog "closes" at once, returning a saved task.
      dialog.open.mockReturnValue({ afterClosed: () => of(aTaskDetails()) });

      button(element, 'New task')?.click();

      expect(dialog.open).toHaveBeenCalledWith(
        TaskFormDialog,
        expect.objectContaining({ data: {} }),
      );
      // Success message, then the list is fetched again.
      expect(notifier.info).toHaveBeenCalledWith('Task created.');
      controller.expectOne('/api/tasks').flush([aTask()]);
    });

    it('opens the edit dialog for a row', async () => {
      const element = await render('ASSIGNER');
      controller.expectOne('/api/tasks').flush([aTask({ id: 4 })]);
      await fixture.whenStable();
      // The user cancels (the dialog returns nothing).
      dialog.open.mockReturnValue({ afterClosed: () => of(undefined) });

      button(element, 'Edit')?.click();

      expect(dialog.open).toHaveBeenCalledWith(
        TaskFormDialog,
        expect.objectContaining({ data: { taskId: 4 } }),
      );
      // Cancelled: no reload.
      controller.expectNone('/api/tasks');
    });

    it('hides New task and Edit from assignees', async () => {
      const element = await render('ASSIGNEE');
      controller.expectOne('/api/tasks').flush([aTask()]);
      await fixture.whenStable();

      expect(button(element, 'New task')).toBeUndefined();
      expect(button(element, 'Edit')).toBeUndefined();
    });
  });

  describe('status change and delete', () => {
    // The table component inside the page.
    function table(): TaskTable {
      return fixture.debugElement.query(By.directive(TaskTable)).componentInstance;
    }

    // Renders the page with one task already loaded.
    async function renderWith(role: Role): Promise<void> {
      await render(role);
      controller.expectOne('/api/tasks').flush([aTask({ id: 4, title: 'Deck' })]);
      await fixture.whenStable();
    }

    it('patches the status and reloads the list', async () => {
      await renderWith('ASSIGNEE');

      // Pretend the user chose a new status in the table.
      table().statusChange.emit({ task: aTask({ id: 4, version: 3 }), status: 'IN_PROGRESS' });
      const patch = controller.expectOne({ method: 'PATCH', url: '/api/tasks/4/status' });
      expect(patch.request.body).toEqual({ status: 'IN_PROGRESS', version: 3 });
      patch.flush(aTaskDetails({ id: 4, status: 'IN_PROGRESS' }));

      // After success the list is fetched again.
      controller.expectOne('/api/tasks').flush([aTask({ id: 4, status: 'IN_PROGRESS' })]);
    });

    it('shows the problem detail of a 409 and refreshes the row', async () => {
      await renderWith('ASSIGNEE');

      // A move the rules do not allow: the server answers 409 with an explanation.
      table().statusChange.emit({ task: aTask({ id: 4 }), status: 'DONE' });
      controller.expectOne('/api/tasks/4/status').flush(
        {
          type: 'https://northwind.example/problems/invalid-status-transition',
          status: 409,
          detail: 'Cannot change status from TODO to DONE. Allowed: IN_PROGRESS.',
        },
        { status: 409, statusText: 'Conflict' },
      );

      // The server's own explanation is shown to the user.
      expect(notifier.error).toHaveBeenCalledWith(
        'Cannot change status from TODO to DONE. Allowed: IN_PROGRESS.',
      );
      controller.expectOne('/api/tasks').flush([aTask({ id: 4 })]);
    });

    it('explains a stale version with a clear message and reloads the list', async () => {
      await renderWith('ASSIGNER');

      // The row on screen has an old version (1); the server detects the conflict.
      table().statusChange.emit({ task: aTask({ id: 4, version: 1 }), status: 'DONE' });
      const patch = controller.expectOne('/api/tasks/4/status');
      expect(patch.request.body).toEqual({ status: 'DONE', version: 1 });
      patch.flush(
        {
          type: 'https://northwind.example/problems/concurrent-modification',
          status: 409,
          detail: 'Task 4 was modified by someone else. Reload it and try again.',
        },
        { status: 409, statusText: 'Conflict' },
      );

      // A fixed friendly message (not the technical detail), and the list refreshes.
      expect(notifier.error).toHaveBeenCalledWith(
        'Someone else changed this task. The list was reloaded.',
      );
      controller.expectOne('/api/tasks').flush([aTask({ id: 4, status: 'IN_PROGRESS' })]);
    });

    it('deletes only after confirmation', async () => {
      await renderWith('ASSIGNER');
      // The user confirms in the (fake) confirmation dialog.
      dialog.open.mockReturnValue({ afterClosed: () => of(true) });

      table().remove.emit(aTask({ id: 4, title: 'Deck' }));

      expect(dialog.open).toHaveBeenCalledWith(ConfirmDialog, expect.anything());
      controller.expectOne({ method: 'DELETE', url: '/api/tasks/4' }).flush(null, {
        status: 204,
        statusText: 'No Content',
      });
      expect(notifier.info).toHaveBeenCalledWith('Task deleted.');
      controller.expectOne('/api/tasks').flush([]);
    });

    it('does nothing when the deletion is cancelled', async () => {
      await renderWith('ASSIGNER');
      // The user cancels the confirmation: no DELETE may be sent.
      dialog.open.mockReturnValue({ afterClosed: () => of(undefined) });

      table().remove.emit(aTask({ id: 4 }));

      controller.expectNone({ method: 'DELETE' });
    });

    it('reports a task that was already deleted (404)', async () => {
      await renderWith('ASSIGNER');
      dialog.open.mockReturnValue({ afterClosed: () => of(true) });

      table().remove.emit(aTask({ id: 4 }));
      controller
        .expectOne({ method: 'DELETE', url: '/api/tasks/4' })
        .flush({ status: 404 }, { status: 404, statusText: 'Not Found' });

      // Someone deleted it first: say so and refresh the list.
      expect(notifier.error).toHaveBeenCalledWith('This task no longer exists.');
      controller.expectOne('/api/tasks').flush([]);
    });
  });

  describe('details', () => {
    // Opens the details dialog from the title button; the fake dialog closes immediately with "result".
    async function openDetailsWith(result: boolean | undefined): Promise<void> {
      const element = await render('ASSIGNEE');
      controller.expectOne('/api/tasks').flush([aTask({ id: 4, title: 'Deck' })]);
      await fixture.whenStable();
      dialog.open.mockReturnValue({ afterClosed: () => of(result) });

      (element.querySelector('button[aria-label="Open details of Deck"]') as HTMLElement).click();

      expect(dialog.open).toHaveBeenCalledWith(
        TaskDetailsDialog,
        expect.objectContaining({ data: { taskId: 4 } }),
      );
    }

    it('opens from the title and skips the reload when nothing changed', async () => {
      // false = "nothing changed": no reload.
      await openDetailsWith(false);
      controller.expectNone('/api/tasks');
    });

    it('reloads after a change, or when closed with Escape', async () => {
      // undefined (Escape/backdrop) may follow a change, so the list is reloaded to be safe.
      await openDetailsWith(undefined);
      controller.expectOne('/api/tasks').flush([]);
    });
  });

  describe('role-based visibility (UI hint only; the backend is the authority)', () => {
    // Summarises which role-dependent controls are on screen.
    function visible(element: HTMLElement) {
      const buttons = [...element.querySelectorAll('button')].map((b) => b.textContent?.trim());
      return {
        newTask: buttons.includes('New task'),
        edit: buttons.includes('Edit'),
        delete: buttons.includes('Delete'),
        filters: element.querySelector('app-task-filters') !== null,
        statusSelect: element.querySelector('app-status-select mat-select') !== null,
      };
    }

    // One table row per role: the expected controls. (The real security is the backend; this is only UI.)
    it.each([
      ['ASSIGNER', { newTask: true, edit: true, delete: true, filters: true, statusSelect: true }],
      [
        'ASSIGNEE',
        { newTask: false, edit: false, delete: false, filters: false, statusSelect: true },
      ],
    ] as const)('%s sees %o', async (role, expected) => {
      const element = await render(role);
      controller.expectOne('/api/tasks').flush([aTask({ allowedTransitions: ['IN_PROGRESS'] })]);
      await fixture.whenStable();

      expect(visible(element)).toEqual(expected);
    });
  });
});
