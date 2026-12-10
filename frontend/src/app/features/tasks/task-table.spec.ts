// Angular test helpers (TestBed and friends): ComponentFixture, TestBed.
import { ComponentFixture, TestBed } from '@angular/core/testing';
// Our own code from ../../core/api/models: TaskSummary.
import { TaskSummary } from '../../core/api/models';
// Our own code from ../../../testing/fixtures: aTask, CAROL.
import { aTask, CAROL } from '../../../testing/fixtures';
// Our own code from ./task-table: TaskTable.
import { TaskTable } from './task-table';

describe('TaskTable', () => {
  // The component under test (kept so tests can subscribe to its outputs).
  let fixture: ComponentFixture<TaskTable>;

  // Renders the table with the given rows and role, returns the HTML element.
  async function render(tasks: TaskSummary[], isAssigner = true): Promise<HTMLElement> {
    await TestBed.configureTestingModule({ imports: [TaskTable] }).compileComponents();
    fixture = TestBed.createComponent(TaskTable);
    fixture.componentRef.setInput('tasks', tasks);
    fixture.componentRef.setInput('isAssigner', isAssigner);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  // Finds a row by the data-task-id attribute the template puts on it.
  function row(element: HTMLElement, id: number): HTMLElement {
    return element.querySelector(`tr[data-task-id="${id}"]`) as HTMLElement;
  }

  it('shows the FR-13 columns with readable values', async () => {
    const element = await render([
      aTask({ status: 'IN_PROGRESS', priority: 'HIGH', assignee: CAROL, dueDate: '2026-12-20' }),
    ]);

    // Read all header texts (spread turns the NodeList into an array).
    const headers = [...element.querySelectorAll('th')].map((th) => th.textContent?.trim());
    // The seven visible columns, in order.
    expect(headers.slice(0, 7)).toEqual([
      'Title',
      'Status',
      'Priority',
      'Due date',
      'Assignee',
      'Created by',
      'Created at',
    ]);
    // The values are shown in human-readable form (labels, formatted date, full names).
    const text = row(element, 1).textContent ?? '';
    expect(text).toContain('Prepare sprint review deck');
    expect(text).toContain('In progress');
    expect(text).toContain('High');
    expect(text).toContain('20 Dec 2026');
    expect(text).toContain('Carol Clark');
    expect(text).toContain('Alice Anderson');
  });

  it('keeps the order returned by the API', async () => {
    // Ids deliberately not sorted: the table must not re-sort what the server sent.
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

    // Row 1 is overdue: highlighted and badged. Row 2 is not.
    expect(row(element, 1).classList).toContain('overdue-row');
    expect(row(element, 1).querySelector('app-overdue-badge')?.textContent).toContain('Overdue');
    expect(row(element, 2).classList).not.toContain('overdue-row');
    expect(row(element, 2).querySelector('app-overdue-badge')).toBeNull();
  });

  it('labels the author column "Assigned by" for assignees', async () => {
    // false = rendered for an assignee.
    const element = await render([aTask()], false);

    const headers = [...element.querySelectorAll('th')].map((th) => th.textContent?.trim());
    expect(headers).toContain('Assigned by');
    expect(headers).not.toContain('Created by');
  });

  describe('role-aware actions', () => {
    // All Edit buttons in the table.
    function editButtons(element: HTMLElement): HTMLButtonElement[] {
      return [...element.querySelectorAll('button')].filter(
        (b) => b.textContent?.trim() === 'Edit',
      );
    }

    it('gives assigners an Edit action per row that emits the task', async () => {
      const task = aTask({ id: 7, title: 'Deck' });
      const element = await render([task], true);
      // Collect what the component emits when Edit is clicked.
      const edited: TaskSummary[] = [];
      fixture.componentInstance.edit.subscribe((t) => edited.push(t));

      const [edit] = editButtons(element);
      // The accessible name says which task the button belongs to.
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

      // No Edit/Delete for assignees (the backend enforces this too)...
      expect(editButtons(element)).toEqual([]);
      expect(element.textContent).not.toContain('Delete');
      // ...but the status dropdown is there.
      expect(element.querySelector('app-status-select mat-select')).not.toBeNull();
      expect(element.querySelector('.mat-column-actions')).toBeNull();
    });
  });

  it('opens the details when the title is activated', async () => {
    const task = aTask({ id: 9, title: 'Deck' });
    const element = await render([task], false);
    const opened: TaskSummary[] = [];
    fixture.componentInstance.open.subscribe((t) => opened.push(t));

    // The title is a button named after the task.
    const title = element.querySelector('button[aria-label="Open details of Deck"]') as HTMLElement;
    expect(title.textContent?.trim()).toBe('Deck');
    title.click();

    expect(opened).toEqual([task]);
  });
});
