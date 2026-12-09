import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { BOB, CAROL, aTaskDetails } from '../../../testing/fixtures';
import { TaskFormDialog, TaskFormDialogData } from './task-form-dialog';

describe('TaskFormDialog', () => {
  let fixture: ComponentFixture<TaskFormDialog>;
  let controller: HttpTestingController;
  let element: HTMLElement;
  const dialogRef = { close: vi.fn() };

  async function open(data: TaskFormDialogData, assignees: 'ok' | 503 = 'ok'): Promise<void> {
    dialogRef.close.mockReset();
    await TestBed.configureTestingModule({
      imports: [TaskFormDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MAT_DIALOG_DATA, useValue: data },
        { provide: MatDialogRef, useValue: dialogRef },
      ],
    }).compileComponents();
    controller = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(TaskFormDialog);
    element = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
    const assigneeRequest = controller.expectOne('/api/users/assignees');
    if (assignees === 'ok') {
      assigneeRequest.flush([BOB, CAROL]);
    } else {
      assigneeRequest.flush(
        { type: 'https://northwind.example/problems/keycloak-unavailable', status: 503 },
        { status: 503, statusText: 'Service Unavailable' },
      );
    }
    await fixture.whenStable();
  }

  function form() {
    return fixture.componentInstance['form'];
  }

  async function submit(): Promise<void> {
    (element.querySelector('button[type="submit"]') as HTMLButtonElement).click();
    await fixture.whenStable();
  }

  function errorsText(): string {
    return [...element.querySelectorAll('mat-error')].map((e) => e.textContent?.trim()).join('|');
  }

  const validValues = {
    title: '  Prepare deck  ',
    description: '   ',
    priority: 'HIGH' as const,
    dueDate: '2026-12-20',
    assigneeId: BOB.id,
  };

  afterEach(() => controller.verify());

  describe('validation', () => {
    beforeEach(() => open({}));

    it('requires title, due date and assignee and sends nothing while invalid', async () => {
      await submit();

      expect(errorsText()).toContain('Title is required.');
      expect(errorsText()).toContain('Due date is required.');
      expect(errorsText()).toContain('Assignee is required.');
      controller.expectNone('/api/tasks');
    });

    it('rejects a title that is blank after trimming', () => {
      form().controls.title.setValue('    ');
      expect(form().controls.title.hasError('blank')).toBe(true);
    });

    it('limits title to 200 and description to 5000 characters after trimming', () => {
      form().controls.title.setValue(`  ${'a'.repeat(200)}  `);
      expect(form().controls.title.valid).toBe(true);
      form().controls.title.setValue('a'.repeat(201));
      expect(form().controls.title.hasError('maxlength')).toBe(true);

      form().controls.description.setValue('d'.repeat(5000));
      expect(form().controls.description.valid).toBe(true);
      form().controls.description.setValue('d'.repeat(5001));
      expect(form().controls.description.hasError('maxlength')).toBe(true);
    });

    it('rejects impossible dates', () => {
      form().controls.dueDate.setValue('2026-02-30');
      expect(form().controls.dueDate.hasError('isoDate')).toBe(true);
    });
  });

  describe('create', () => {
    beforeEach(() => open({}));

    it('posts trimmed values with the date as a plain string and closes with the result', async () => {
      form().setValue(validValues);
      await submit();

      const request = controller.expectOne({ method: 'POST', url: '/api/tasks' });
      expect(request.request.body).toEqual({
        title: 'Prepare deck',
        description: null,
        priority: 'HIGH',
        dueDate: '2026-12-20',
        assigneeId: BOB.id,
      });
      const created = aTaskDetails({ id: 9 });
      request.flush(created, { status: 201, statusText: 'Created' });
      await fixture.whenStable();

      expect(dialogRef.close).toHaveBeenCalledWith(created);
    });

    it('maps 400 field errors onto the matching controls', async () => {
      form().setValue(validValues);
      await submit();

      controller.expectOne('/api/tasks').flush(
        {
          type: 'https://northwind.example/problems/validation-error',
          status: 400,
          errors: [{ field: 'assigneeId', message: 'cannot assign a task to yourself' }],
        },
        { status: 400, statusText: 'Bad Request' },
      );
      await fixture.whenStable();

      expect(form().controls.assigneeId.getError('server')).toBe(
        'cannot assign a task to yourself',
      );
      expect(errorsText()).toContain('cannot assign a task to yourself');
      expect(dialogRef.close).not.toHaveBeenCalled();
    });

    it('explains a 503 from the assignee check', async () => {
      form().setValue(validValues);
      await submit();

      controller
        .expectOne('/api/tasks')
        .flush({ status: 503 }, { status: 503, statusText: 'Service Unavailable' });
      await fixture.whenStable();

      expect(element.querySelector('[role="alert"]')?.textContent).toContain(
        'assignee list is unavailable',
      );
    });
  });

  it('says when the assignee list cannot be loaded (503)', async () => {
    await open({}, 503);

    expect(element.textContent).toContain('Assignee list unavailable');
  });

  describe('edit', () => {
    const task = aTaskDetails({ id: 5, title: 'Old', assignee: CAROL, version: 3 });

    beforeEach(async () => {
      await open({ taskId: 5 });
      controller.expectOne({ method: 'GET', url: '/api/tasks/5' }).flush(task);
      await fixture.whenStable();
    });

    it('loads the task and sends its version with the update', async () => {
      expect(form().getRawValue()).toEqual({
        title: 'Old',
        description: 'Slides for Friday.',
        priority: 'MEDIUM',
        dueDate: '2026-12-20',
        assigneeId: CAROL.id,
      });

      form().controls.title.setValue('New title');
      await submit();

      const request = controller.expectOne({ method: 'PUT', url: '/api/tasks/5' });
      expect(request.request.body).toMatchObject({ title: 'New title', version: 3 });
      request.flush(aTaskDetails({ id: 5, version: 4 }));
    });

    it('offers a reload after a concurrent modification (409)', async () => {
      await submit();
      controller.expectOne({ method: 'PUT', url: '/api/tasks/5' }).flush(
        {
          type: 'https://northwind.example/problems/concurrent-modification',
          status: 409,
          detail: 'The task was changed by someone else.',
        },
        { status: 409, statusText: 'Conflict' },
      );
      await fixture.whenStable();

      const alert = element.querySelector('[role="alert"]');
      expect(alert?.textContent).toContain('Someone else changed this task');
      const reload = [...(alert?.querySelectorAll('button') ?? [])].find((b) =>
        b.textContent?.includes('Reload'),
      );
      reload?.click();
      controller
        .expectOne({ method: 'GET', url: '/api/tasks/5' })
        .flush(aTaskDetails({ id: 5, title: 'Changed elsewhere', version: 4 }));
      await fixture.whenStable();

      expect(form().controls.title.value).toBe('Changed elsewhere');
      await submit();
      const retry = controller.expectOne({ method: 'PUT', url: '/api/tasks/5' });
      expect(retry.request.body.version).toBe(4);
      retry.flush(aTaskDetails({ id: 5, version: 5 }));
    });
  });

  describe('edit when the task cannot be loaded', () => {
    beforeEach(async () => {
      await open({ taskId: 5 });
      controller
        .expectOne({ method: 'GET', url: '/api/tasks/5' })
        .flush({ status: 500 }, { status: 500, statusText: 'Server Error' });
      await fixture.whenStable();
    });

    function saveButton(): HTMLButtonElement {
      return element.querySelector('button[type="submit"]') as HTMLButtonElement;
    }

    it('never falls back to creating a task', async () => {
      expect(saveButton().disabled).toBe(true);
      form().setValue(validValues);
      fixture.componentInstance['save']();
      await fixture.whenStable();

      controller.expectNone({ method: 'POST' });
      controller.expectNone({ method: 'PUT' });
    });

    it('shows the load error and retries', async () => {
      const alert = element.querySelector('[role="alert"]');
      expect(alert?.textContent).toContain('The task could not be loaded.');
      const retry = [...(alert?.querySelectorAll('button') ?? [])].find(
        (b) => b.textContent?.trim() === 'Try again',
      );
      retry?.click();

      controller
        .expectOne({ method: 'GET', url: '/api/tasks/5' })
        .flush(aTaskDetails({ id: 5, version: 2 }));
      await fixture.whenStable();

      expect(element.querySelector('[role="alert"]')).toBeNull();
      expect(saveButton().disabled).toBe(false);
    });
  });
});
