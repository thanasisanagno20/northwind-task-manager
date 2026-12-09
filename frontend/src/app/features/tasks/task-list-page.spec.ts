import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { AuthService } from '../../core/auth/auth.service';
import { Role } from '../../core/auth/auth.models';
import { aTask, fakeAuth } from '../../../testing/fixtures';
import { TaskListPage } from './task-list-page';

describe('TaskListPage', () => {
  let fixture: ComponentFixture<TaskListPage>;
  let controller: HttpTestingController;

  async function render(role: Role = 'ASSIGNER'): Promise<HTMLElement> {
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
});
