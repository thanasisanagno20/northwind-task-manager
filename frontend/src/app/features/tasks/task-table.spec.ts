import { ComponentFixture, TestBed } from '@angular/core/testing';
import { TaskSummary } from '../../core/api/models';
import { aTask, CAROL } from '../../../testing/fixtures';
import { TaskTable } from './task-table';

describe('TaskTable', () => {
  let fixture: ComponentFixture<TaskTable>;

  async function render(tasks: TaskSummary[], isAssigner = true): Promise<HTMLElement> {
    await TestBed.configureTestingModule({ imports: [TaskTable] }).compileComponents();
    fixture = TestBed.createComponent(TaskTable);
    fixture.componentRef.setInput('tasks', tasks);
    fixture.componentRef.setInput('isAssigner', isAssigner);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  function row(element: HTMLElement, id: number): HTMLElement {
    return element.querySelector(`tr[data-task-id="${id}"]`) as HTMLElement;
  }

  it('shows the FR-13 columns with readable values', async () => {
    const element = await render([
      aTask({ status: 'IN_PROGRESS', priority: 'HIGH', assignee: CAROL, dueDate: '2026-12-20' }),
    ]);

    const headers = [...element.querySelectorAll('th')].map((th) => th.textContent?.trim());
    expect(headers.slice(0, 7)).toEqual([
      'Title',
      'Status',
      'Priority',
      'Due date',
      'Assignee',
      'Created by',
      'Created at',
    ]);
    const text = row(element, 1).textContent ?? '';
    expect(text).toContain('Prepare sprint review deck');
    expect(text).toContain('In progress');
    expect(text).toContain('High');
    expect(text).toContain('20 Dec 2026');
    expect(text).toContain('Carol Clark');
    expect(text).toContain('Alice Anderson');
  });

  it('keeps the order returned by the API', async () => {
    const element = await render([aTask({ id: 3 }), aTask({ id: 1 }), aTask({ id: 2 })]);

    const ids = [...element.querySelectorAll('tr[data-task-id]')].map((tr) =>
      tr.getAttribute('data-task-id'),
    );
    expect(ids).toEqual(['3', '1', '2']);
  });

  it('highlights overdue rows and shows an Overdue badge from the API flag', async () => {
    const element = await render([
      aTask({ id: 1, overdue: true }),
      aTask({ id: 2, overdue: false }),
    ]);

    expect(row(element, 1).classList).toContain('overdue-row');
    expect(row(element, 1).querySelector('app-overdue-badge')?.textContent).toContain('Overdue');
    expect(row(element, 2).classList).not.toContain('overdue-row');
    expect(row(element, 2).querySelector('app-overdue-badge')).toBeNull();
  });

  it('labels the author column "Assigned by" for assignees', async () => {
    const element = await render([aTask()], false);

    const headers = [...element.querySelectorAll('th')].map((th) => th.textContent?.trim());
    expect(headers).toContain('Assigned by');
    expect(headers).not.toContain('Created by');
  });

  describe('role-aware actions', () => {
    function editButtons(element: HTMLElement): HTMLButtonElement[] {
      return [...element.querySelectorAll('button')].filter(
        (b) => b.textContent?.trim() === 'Edit',
      );
    }

    it('gives assigners an Edit action per row that emits the task', async () => {
      const task = aTask({ id: 7, title: 'Deck' });
      const element = await render([task], true);
      const edited: TaskSummary[] = [];
      fixture.componentInstance.edit.subscribe((t) => edited.push(t));

      const [edit] = editButtons(element);
      expect(edit.getAttribute('aria-label')).toBe('Edit task Deck');
      edit.click();

      expect(edited).toEqual([task]);
    });

    it('gives assigners a Delete action per row that emits the task', async () => {
      const task = aTask({ id: 7, title: 'Deck' });
      const element = await render([task], true);
      const removed: TaskSummary[] = [];
      fixture.componentInstance.remove.subscribe((t) => removed.push(t));

      const remove = [...element.querySelectorAll('button')].find(
        (b) => b.textContent?.trim() === 'Delete',
      );
      expect(remove?.getAttribute('aria-label')).toBe('Delete task Deck');
      remove?.click();

      expect(removed).toEqual([task]);
    });

    it('shows no edit/delete actions to assignees but lets them change status', async () => {
      const element = await render([aTask({ allowedTransitions: ['IN_PROGRESS'] })], false);

      expect(editButtons(element)).toEqual([]);
      expect(element.textContent).not.toContain('Delete');
      expect(element.querySelector('app-status-select mat-select')).not.toBeNull();
      expect(element.querySelector('.mat-column-actions')).toBeNull();
    });
  });

  it('opens the details when the title is activated', async () => {
    const task = aTask({ id: 9, title: 'Deck' });
    const element = await render([task], false);
    const opened: TaskSummary[] = [];
    fixture.componentInstance.open.subscribe((t) => opened.push(t));

    const title = element.querySelector('button[aria-label="Open details of Deck"]') as HTMLElement;
    expect(title.textContent?.trim()).toBe('Deck');
    title.click();

    expect(opened).toEqual([task]);
  });
});
