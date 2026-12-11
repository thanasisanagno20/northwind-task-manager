// Angular HTTP client and interceptors: provideHttpClient.
import { provideHttpClient } from '@angular/common/http';
// Angular fake HTTP backend for tests: HttpTestingController, provideHttpClientTesting.
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
// Angular test helpers (TestBed and friends): ComponentFixture, TestBed.
import { ComponentFixture, TestBed } from '@angular/core/testing';
// Angular Material dialogs: MAT_DIALOG_DATA, MatDialogRef.
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
// Our own code from ../../../testing/fixtures: BOB, CAROL, aTaskDetails.
import { BOB, CAROL, aTaskDetails } from '../../../testing/fixtures';
// Our own code from ./task-form-dialog: TaskFormDialog, TaskFormDialogData.
import { TaskFormDialog, TaskFormDialogData } from './task-form-dialog';

// Test group: TaskFormDialog.
describe('TaskFormDialog', () => {
  // Component, fake HTTP server, its HTML and a spy for the dialog reference.
  let fixture: ComponentFixture<TaskFormDialog>;
  // Variable controller (HttpTestingController), filled in before each test.
  let controller: HttpTestingController;
  // Variable element (HTMLElement), filled in before each test.
  let element: HTMLElement;
  // Local value dialogRef: { close: vi.fn() }
  const dialogRef = { close: vi.fn() };

  // Opens the dialog (create mode, or edit mode when data has a taskId) and answers the assignee request
  // either with a list or with a 503 (Keycloak down).
  async function open(data: TaskFormDialogData, assignees: 'ok' | 503 = 'ok'): Promise<void> {
    // Call mockReset on dialogRef.close.
    dialogRef.close.mockReset();
    // Call configureTestingModule on TestBed.
    await TestBed.configureTestingModule({
      // Components and modules this component uses in its template.
      imports: [TaskFormDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MAT_DIALOG_DATA, useValue: data },
        { provide: MatDialogRef, useValue: dialogRef },
      ],
    }).compileComponents();
    // Set controller to TestBed.inject(HttpTestingController).
    controller = TestBed.inject(HttpTestingController);
    // Set fixture to TestBed.createComponent(TaskFormDialog).
    fixture = TestBed.createComponent(TaskFormDialog);
    // Set element to fixture.nativeElement as HTMLElement.
    element = fixture.nativeElement as HTMLElement;
    // Wait for the component to render and finish async work.
    await fixture.whenStable();
    // The dialog always asks for the assignee list first.
    const assigneeRequest = controller.expectOne('/api/users/assignees');
    // Condition: assignees === 'ok'.
    if (assignees === 'ok') {
      // Answer the pending request with this body.
      assigneeRequest.flush([BOB, CAROL]);
      // Otherwise:
    } else {
      // Answer the pending request with this body.
      assigneeRequest.flush(
        { type: 'https://northwind.example/problems/keycloak-unavailable', status: 503 },
        { status: 503, statusText: 'Service Unavailable' },
      );
    }
    await fixture.whenStable();
  }

  // Gives tests access to the (protected) form.
  function form() {
    // Gives back fixture.componentInstance['form'].
    return fixture.componentInstance['form'];
  }

  // Clicks the submit button like a user.
  async function submit(): Promise<void> {
    // Run: (element.querySelector('button[type="submit"]') as HTMLButtonElement)...
    (element.querySelector('button[type="submit"]') as HTMLButtonElement).click();
    // Wait for the component to render and finish async work.
    await fixture.whenStable();
  }

  // All visible validation messages joined with "|".
  function errorsText(): string {
    // Gives back [...element.querySelectorAll('mat-error')].map((e) => ....
    return [...element.querySelectorAll('mat-error')].map((e) => e.textContent?.trim()).join('|');
  }

  // A valid form: the title has spaces around it and the description is only spaces, to prove trimming.
  const validValues = {
    // Property title: ' Prepare deck '.
    title: '  Prepare deck  ',
    description: '   ',
    priority: 'HIGH' as const,
    dueDate: '2026-12-20',
    assigneeId: BOB.id,
  };

  // No request may be left unanswered or unexpected.
  afterEach(() => controller.verify());

  // Test group: validation.
  describe('validation', () => {
    // Runs before every test in this group.
    beforeEach(() => open({}));

    // Test: requires title, due date and assignee and sends nothing while invalid.
    it('requires title, due date and assignee and sends nothing while invalid', async () => {
      // Submit an empty form.
      await submit();

      // Checks that errorsText() contains 'Title is required.'.
      expect(errorsText()).toContain('Title is required.');
      // Checks that errorsText() contains 'Due date is required.'.
      expect(errorsText()).toContain('Due date is required.');
      // Checks that errorsText() contains 'Assignee is required.'.
      expect(errorsText()).toContain('Assignee is required.');
      // Nothing was sent to the server.
      controller.expectNone('/api/tasks');
    });

    // Test: rejects a title that is blank after trimming.
    it('rejects a title that is blank after trimming', () => {
      // Call form.
      form().controls.title.setValue('    ');
      // Checks that form().controls.title.hasError('blank') is true.
      expect(form().controls.title.hasError('blank')).toBe(true);
    });

    // Test: limits title to 200 and description to 5000 characters after trimming.
    it('limits title to 200 and description to 5000 characters after trimming', () => {
      // Exactly 200 characters (plus spaces that do not count) is fine; 201 is too long.
      form().controls.title.setValue(`  ${'a'.repeat(200)}  `);
      // Checks that form().controls.title.valid is true.
      expect(form().controls.title.valid).toBe(true);
      // Call form.
      form().controls.title.setValue('a'.repeat(201));
      // Checks that form().controls.title.hasError('maxleng... is true.
      expect(form().controls.title.hasError('maxlength')).toBe(true);

      // Same for the description with 5000.
      form().controls.description.setValue('d'.repeat(5000));
      // Checks that form().controls.description.valid is true.
      expect(form().controls.description.valid).toBe(true);
      // Call form.
      form().controls.description.setValue('d'.repeat(5001));
      // Checks that form().controls.description.hasError('m... is true.
      expect(form().controls.description.hasError('maxlength')).toBe(true);
    });

    // Test: rejects impossible dates.
    it('rejects impossible dates', () => {
      // There is no February 30.
      form().controls.dueDate.setValue('2026-02-30');
      // Checks that form().controls.dueDate.hasError('isoDa... is true.
      expect(form().controls.dueDate.hasError('isoDate')).toBe(true);
    });
  });

  // Test group: create.
  describe('create', () => {
    // Runs before every test in this group.
    beforeEach(() => open({}));

    // Test: posts trimmed values with the date as a plain string and closes with the result.
    it('posts trimmed values with the date as a plain string and closes with the result', async () => {
      // Call form.
      form().setValue(validValues);
      // Call submit.
      await submit();

      // Local value request: controller.expectOne({ method: 'POST', url: '/api/tasks' })
      const request = controller.expectOne({ method: 'POST', url: '/api/tasks' });
      // Trimmed title; a blank description becomes null; the date stays a plain string.
      expect(request.request.body).toEqual({
        // Property title: 'Prepare deck'.
        title: 'Prepare deck',
        description: null,
        priority: 'HIGH',
        dueDate: '2026-12-20',
        assigneeId: BOB.id,
      });
      const created = aTaskDetails({ id: 9 });
      // Answer the pending request with this body.
      request.flush(created, { status: 201, statusText: 'Created' });
      // Wait for the component to render and finish async work.
      await fixture.whenStable();

      // The dialog closes handing the created task back to the page.
      expect(dialogRef.close).toHaveBeenCalledWith(created);
    });

    // Test: maps 400 field errors onto the matching controls.
    it('maps 400 field errors onto the matching controls', async () => {
      // Call form.
      form().setValue(validValues);
      // Call submit.
      await submit();

      // The server rejects the assignee (for example the caller picked themselves).
      controller.expectOne('/api/tasks').flush(
        {
          type: 'https://northwind.example/problems/validation-error',
          status: 400,
          errors: [{ field: 'assigneeId', message: 'cannot assign a task to yourself' }],
        },
        { status: 400, statusText: 'Bad Request' },
      );
      await fixture.whenStable();

      // Call expect.
      expect(form().controls.assigneeId.getError('server')).toBe(
        'cannot assign a task to yourself',
      );
      // The message is visible next to the field, and the dialog stays open.
      expect(errorsText()).toContain('cannot assign a task to yourself');
      // Checks that dialogRef.close not was called.
      expect(dialogRef.close).not.toHaveBeenCalled();
    });

    // Test: explains a 503 from the assignee check.
    it('explains a 503 from the assignee check', async () => {
      // Call form.
      form().setValue(validValues);
      // Call submit.
      await submit();

      // Keycloak is down while the backend verifies the assignee.
      controller
        .expectOne('/api/tasks')
        // Answer the pending request with this body.
        .flush({ status: 503 }, { status: 503, statusText: 'Service Unavailable' });
      // Wait for the component to render and finish async work.
      await fixture.whenStable();

      // Call expect.
      expect(element.querySelector('[role="alert"]')?.textContent).toContain(
        'assignee list is unavailable',
      );
    });
  });

  it('says when the assignee list cannot be loaded (503)', async () => {
    // The assignee list request fails with 503.
    await open({}, 503);

    // Checks that element.textContent contains 'Assignee list unavailable'.
    expect(element.textContent).toContain('Assignee list unavailable');
  });

  // Test group: edit.
  describe('edit', () => {
    // The task to edit, at version 3.
    const task = aTaskDetails({ id: 5, title: 'Old', assignee: CAROL, version: 3 });

    // Runs before every test in this group.
    beforeEach(async () => {
      // Edit mode: the dialog fetches the task after the assignees.
      await open({ taskId: 5 });
      // Expect exactly one HTTP request to { method: 'GET', url: '/api/tasks/5' }.
      controller.expectOne({ method: 'GET', url: '/api/tasks/5' }).flush(task);
      // Wait for the component to render and finish async work.
      await fixture.whenStable();
    });

    // Test: loads the task and sends its version with the update.
    it('loads the task and sends its version with the update', async () => {
      // The form is filled with the loaded task.
      expect(form().getRawValue()).toEqual({
        // Property title: 'Old'.
        title: 'Old',
        description: 'Slides for Friday.',
        priority: 'MEDIUM',
        dueDate: '2026-12-20',
        assigneeId: CAROL.id,
      });

      form().controls.title.setValue('New title');
      // Call submit.
      await submit();

      // Local value request: controller.expectOne({ method: 'PUT', url: '/api/tasks/5' })
      const request = controller.expectOne({ method: 'PUT', url: '/api/tasks/5' });
      // The update includes the loaded version (3).
      expect(request.request.body).toMatchObject({ title: 'New title', version: 3 });
      // Answer the pending request with this body.
      request.flush(aTaskDetails({ id: 5, version: 4 }));
    });

    // Test: offers a reload after a concurrent modification (409).
    it('offers a reload after a concurrent modification (409)', async () => {
      // Save without changes; the server says the task changed meanwhile.
      await submit();
      // Expect exactly one HTTP request to { method: 'PUT', url: '/api/tasks/5' }.
      controller.expectOne({ method: 'PUT', url: '/api/tasks/5' }).flush(
        {
          type: 'https://northwind.example/problems/concurrent-modification',
          status: 409,
          detail: 'The task was changed by someone else.',
        },
        { status: 409, statusText: 'Conflict' },
      );
      await fixture.whenStable();

      // Local value alert: element.querySelector('[role="alert"]')
      const alert = element.querySelector('[role="alert"]');
      // Checks that alert?.textContent contains 'Someone else changed this task'.
      expect(alert?.textContent).toContain('Someone else changed this task');
      // Click "Reload task": the dialog re-reads the latest version.
      const reload = [...(alert?.querySelectorAll('button') ?? [])].find((b) =>
        b.textContent?.includes('Reload'),
      );
      reload?.click();
      // Start of a call chain on controller.
      controller
        .expectOne({ method: 'GET', url: '/api/tasks/5' })
        // Answer the pending request with this body.
        .flush(aTaskDetails({ id: 5, title: 'Changed elsewhere', version: 4 }));
      // Wait for the component to render and finish async work.
      await fixture.whenStable();

      // The form shows the other person's change, and saving now uses version 4.
      expect(form().controls.title.value).toBe('Changed elsewhere');
      // Call submit.
      await submit();
      // Local value retry: controller.expectOne({ method: 'PUT', url: '/api/tasks/5' })
      const retry = controller.expectOne({ method: 'PUT', url: '/api/tasks/5' });
      // Checks that retry.request.body.version is 4.
      expect(retry.request.body.version).toBe(4);
      // Answer the pending request with this body.
      retry.flush(aTaskDetails({ id: 5, version: 5 }));
    });
  });

  // Test group: edit when the task cannot be loaded.
  describe('edit when the task cannot be loaded', () => {
    // Runs before every test in this group.
    beforeEach(async () => {
      // Call open.
      await open({ taskId: 5 });
      // Loading the task to edit fails with a server error.
      controller
        .expectOne({ method: 'GET', url: '/api/tasks/5' })
        // Answer the pending request with this body.
        .flush({ status: 500 }, { status: 500, statusText: 'Server Error' });
      // Wait for the component to render and finish async work.
      await fixture.whenStable();
    });

    // The submit button.
    function saveButton(): HTMLButtonElement {
      // Gives back element.querySelector('button[type="submit"]') as HTML....
      return element.querySelector('button[type="submit"]') as HTMLButtonElement;
    }

    // Test: never falls back to creating a task.
    it('never falls back to creating a task', async () => {
      // Save is disabled, and even calling save() directly must do nothing.
      expect(saveButton().disabled).toBe(true);
      // Call form.
      form().setValue(validValues);
      // Run: fixture.componentInstance['save']()
      fixture.componentInstance['save']();
      // Wait for the component to render and finish async work.
      await fixture.whenStable();

      // Neither a create nor an update was sent (a half-loaded edit must never create a duplicate).
      controller.expectNone({ method: 'POST' });
      // Call expectNone on controller.
      controller.expectNone({ method: 'PUT' });
    });

    // Test: shows the load error and retries.
    it('shows the load error and retries', async () => {
      // Local value alert: element.querySelector('[role="alert"]')
      const alert = element.querySelector('[role="alert"]');
      // Checks that alert?.textContent contains 'The task could not be loaded.'.
      expect(alert?.textContent).toContain('The task could not be loaded.');
      // Local value retry: [...(alert?.querySelectorAll('button') ?? [])].find( ...
      const retry = [...(alert?.querySelectorAll('button') ?? [])].find(
        (b) => b.textContent?.trim() === 'Try again',
      );
      retry?.click();

      // The retry succeeds.
      controller
        .expectOne({ method: 'GET', url: '/api/tasks/5' })
        // Answer the pending request with this body.
        .flush(aTaskDetails({ id: 5, version: 2 }));
      // Wait for the component to render and finish async work.
      await fixture.whenStable();

      // The error disappears and Save works again.
      expect(element.querySelector('[role="alert"]')).toBeNull();
      // Checks that saveButton().disabled is false.
      expect(saveButton().disabled).toBe(false);
    });
  });
});
