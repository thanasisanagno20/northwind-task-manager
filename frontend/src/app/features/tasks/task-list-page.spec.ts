import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { AuthService } from '../../core/auth/auth.service';
import { Role } from '../../core/auth/auth.models';
import { BOB, CAROL, aTask, fakeAuth } from '../../../testing/fixtures';
import { TaskFilters } from './task-filters';
import { TaskListPage } from './task-list-page';

describe('TaskListPage', () => {
  let fixture: ComponentFixture<TaskListPage>;
  let controller: HttpTestingController;

  /** Renders the page; for assigners it also answers the assignee-list request. */
  async function render(role: Role = 'ASSIGNER', flushAssignees = true): Promise<HTMLElement> {
    await TestBed.configureTestingModule({
      imports: [TaskListPage],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: fakeAuth(role) },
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
});
