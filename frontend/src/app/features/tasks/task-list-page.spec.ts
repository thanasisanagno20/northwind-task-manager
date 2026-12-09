import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { By } from '@angular/platform-browser';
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
  let fixture: ComponentFixture<TaskListPage>;
  let controller: HttpTestingController;

  const dialog = { open: vi.fn() };
  const notifier = { info: vi.fn(), error: vi.fn() };

  /** Renders the page; for assigners it also answers the assignee-list request. */
  async function render(role: Role = 'ASSIGNER', flushAssignees = true): Promise<HTMLElement> {
    dialog.open.mockReset();
    notifier.info.mockReset();
    notifier.error.mockReset();
    await TestBed.configureTestingModule({
      imports: [TaskListPage],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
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

  afterEach(() => controller.verify());

  it('shows a loading indicator, then the rows', async () => {
    const element = await render();
    expect(element.querySelector('mat-progress-bar')).not.toBeNull();

    controller.expectOne('/api/tasks').flush([aTask({ id: 1 }), aTask({ id: 2 })]);
    await fixture.whenStable();

    expect(element.querySelector('mat-progress-bar')).toBeNull();
    expect(element.querySelectorAll('tr[data-task-id]').length).toBe(2);
  });

  it('shows an empty state', async () => {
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

    alert?.querySelector('button')?.click();
    controller.expectOne('/api/tasks').flush([aTask()]);
    await fixture.whenStable();
    expect(element.querySelector('[role="alert"]')).toBeNull();
  });

  describe('filters', () => {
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

      filters().filterChange.emit({ status: 'IN_PROGRESS', assigneeId: BOB.id });
      const filtered = controller.expectOne((r) => r.url === '/api/tasks');
      expect(filtered.request.params.get('status')).toBe('IN_PROGRESS');
      expect(filtered.request.params.get('assigneeId')).toBe(BOB.id);
      filtered.flush([]);
      await fixture.whenStable();
      expect(fixture.nativeElement.textContent).toContain('No tasks match the selected filters.');

      filters().filterChange.emit({});
      const cleared = controller.expectOne('/api/tasks');
      expect(cleared.request.params.keys()).toEqual([]);
      cleared.flush([]);
    });

    it('mark the assignee filter unavailable when the list fails (503)', async () => {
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

      expect(element.querySelector('app-task-filters')).toBeNull();
      controller.expectNone('/api/users/assignees');
    });
  });

  describe('create and edit', () => {
    function button(element: HTMLElement, text: string): HTMLButtonElement | undefined {
      return [...element.querySelectorAll('button')].find((b) => b.textContent?.trim() === text);
    }

    it('lets assigners open the create dialog and reloads after saving', async () => {
      const element = await render('ASSIGNER');
      controller.expectOne('/api/tasks').flush([]);
      await fixture.whenStable();
      dialog.open.mockReturnValue({ afterClosed: () => of(aTaskDetails()) });

      button(element, 'New task')?.click();

      expect(dialog.open).toHaveBeenCalledWith(
        TaskFormDialog,
        expect.objectContaining({ data: {} }),
      );
      expect(notifier.info).toHaveBeenCalledWith('Task created.');
      controller.expectOne('/api/tasks').flush([aTask()]);
    });

    it('opens the edit dialog for a row', async () => {
      const element = await render('ASSIGNER');
      controller.expectOne('/api/tasks').flush([aTask({ id: 4 })]);
      await fixture.whenStable();
      dialog.open.mockReturnValue({ afterClosed: () => of(undefined) });

      button(element, 'Edit')?.click();

      expect(dialog.open).toHaveBeenCalledWith(
        TaskFormDialog,
        expect.objectContaining({ data: { taskId: 4 } }),
      );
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
    function table(): TaskTable {
      return fixture.debugElement.query(By.directive(TaskTable)).componentInstance;
    }

    async function renderWith(role: Role): Promise<void> {
      await render(role);
      controller.expectOne('/api/tasks').flush([aTask({ id: 4, title: 'Deck' })]);
      await fixture.whenStable();
    }

    it('patches the status and reloads the list', async () => {
      await renderWith('ASSIGNEE');

      table().statusChange.emit({ task: aTask({ id: 4, version: 3 }), status: 'IN_PROGRESS' });
      const patch = controller.expectOne({ method: 'PATCH', url: '/api/tasks/4/status' });
      expect(patch.request.body).toEqual({ status: 'IN_PROGRESS', version: 3 });
      patch.flush(aTaskDetails({ id: 4, status: 'IN_PROGRESS' }));

      controller.expectOne('/api/tasks').flush([aTask({ id: 4, status: 'IN_PROGRESS' })]);
    });

    it('shows the problem detail of a 409 and refreshes the row', async () => {
      await renderWith('ASSIGNEE');

      table().statusChange.emit({ task: aTask({ id: 4 }), status: 'DONE' });
      controller.expectOne('/api/tasks/4/status').flush(
        {
          type: 'https://northwind.example/problems/invalid-status-transition',
          status: 409,
          detail: 'Cannot change status from TODO to DONE. Allowed: IN_PROGRESS.',
        },
        { status: 409, statusText: 'Conflict' },
      );

      expect(notifier.error).toHaveBeenCalledWith(
        'Cannot change status from TODO to DONE. Allowed: IN_PROGRESS.',
      );
      controller.expectOne('/api/tasks').flush([aTask({ id: 4 })]);
    });

    it('explains a stale version with a clear message and reloads the list', async () => {
      await renderWith('ASSIGNER');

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

      expect(notifier.error).toHaveBeenCalledWith(
        'Someone else changed this task. The list was reloaded.',
      );
      controller.expectOne('/api/tasks').flush([aTask({ id: 4, status: 'IN_PROGRESS' })]);
    });

    it('deletes only after confirmation', async () => {
      await renderWith('ASSIGNER');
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

      expect(notifier.error).toHaveBeenCalledWith('This task no longer exists.');
      controller.expectOne('/api/tasks').flush([]);
    });
  });

  describe('details', () => {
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
      await openDetailsWith(false);
      controller.expectNone('/api/tasks');
    });

    it('reloads after a change, or when closed with Escape', async () => {
      await openDetailsWith(undefined);
      controller.expectOne('/api/tasks').flush([]);
    });
  });

  describe('role-based visibility (UI hint only; the backend is the authority)', () => {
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
