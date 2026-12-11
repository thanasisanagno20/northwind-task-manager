// Angular test helpers (TestBed and friends): ComponentFixture, TestBed.
import { ComponentFixture, TestBed } from '@angular/core/testing';
// Our own code from ../../core/api/models: TaskSummary.
import { TaskSummary } from '../../core/api/models';
// Our own code from ../../../testing/fixtures: aTask, CAROL.
import { aTask, CAROL } from '../../../testing/fixtures';
// Our own code from ./task-table: TaskTable.
import { TaskTable } from './task-table';

// Test group: TaskTable.
describe('TaskTable', () => {
  // The component under test (kept so tests can subscribe to its outputs).
  let fixture: ComponentFixture<TaskTable>;

  // Renders the table with the given rows and role, returns the HTML element.
  async function render(tasks: TaskSummary[], isAssigner = true): Promise<HTMLElement> {
    // Call configureTestingModule on TestBed.
    await TestBed.configureTestingModule({ imports: [TaskTable] }).compileComponents();
    // Set fixture to TestBed.createComponent(TaskTable).
    fixture = TestBed.createComponent(TaskTable);
    // Call setInput on fixture.componentRef.
    fixture.componentRef.setInput('tasks', tasks);
    // Call setInput on fixture.componentRef.
    fixture.componentRef.setInput('isAssigner', isAssigner);
    // Wait for the component to render and finish async work.
    await fixture.whenStable();
    // Gives back fixture.nativeElement as HTMLElement.
    return fixture.nativeElement as HTMLElement;
  }

  // Finds a row by the data-task-id attribute the template puts on it.
  function row(element: HTMLElement, id: number): HTMLElement {
    // Gives back element.querySelector(`tr[data-task-id="${id}"]`) as H....
    return element.querySelector(`tr[data-task-id="${id}"]`) as HTMLElement;
  }

  // Test: shows the FR-13 columns with readable values.
  it('shows the FR-13 columns with readable values', async () => {
    // Local value element: await render([ ...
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
    // Checks that text contains 'Prepare sprint review deck'.
    expect(text).toContain('Prepare sprint review deck');
    // Checks that text contains 'In progress'.
    expect(text).toContain('In progress');
    // Checks that text contains 'High'.
    expect(text).toContain('High');
    // Checks that text contains '20 Dec 2026'.
    expect(text).toContain('20 Dec 2026');
    // Checks that text contains 'Carol Clark'.
    expect(text).toContain('Carol Clark');
    // Checks that text contains 'Alice Anderson'.
    expect(text).toContain('Alice Anderson');
  });

  // Test: keeps the order returned by the API.
  it('keeps the order returned by the API', async () => {
    // Ids deliberately not sorted: the table must not re-sort what the server sent.
    const element = await render([aTask({ id: 3 }), aTask({ id: 1 }), aTask({ id: 2 })]);

    // Local value ids: [...element.querySelectorAll('tr[data-task-id]')].map((tr) ... ...
    const ids = [...element.querySelectorAll('tr[data-task-id]')].map((tr) =>
      tr.getAttribute('data-task-id'),
    );
    expect(ids).toEqual(['3', '1', '2']);
  });

  // Test: highlights overdue rows and shows an Overdue badge from the API flag.
  it('highlights overdue rows and shows an Overdue badge from the API flag', async () => {
    // Local value element: await render([ ...
    const element = await render([
      aTask({ id: 1, overdue: true }),
      aTask({ id: 2, overdue: false }),
    ]);

    // Row 1 is overdue: highlighted and badged. Row 2 is not.
    expect(row(element, 1).classList).toContain('overdue-row');
    // Checks that row(element, 1 query selector 'app-overdue-badge')?.textCon....
    expect(row(element, 1).querySelector('app-overdue-badge')?.textContent).toContain('Overdue');
    // Checks that row(element, 2).classList not contains 'overdue-row'.
    expect(row(element, 2).classList).not.toContain('overdue-row');
    // Checks that row(element, 2 query selector 'app-overdue-badge')).toBeNul....
    expect(row(element, 2).querySelector('app-overdue-badge')).toBeNull();
  });

  // Test: labels the author column .
  it('labels the author column "Assigned by" for assignees', async () => {
    // false = rendered for an assignee.
    const element = await render([aTask()], false);

    // Local value headers: [...element.querySelectorAll('th')].map((th) => th.textCont...
    const headers = [...element.querySelectorAll('th')].map((th) => th.textContent?.trim());
    // Checks that headers contains 'Assigned by'.
    expect(headers).toContain('Assigned by');
    // Checks that headers not contains 'Created by'.
    expect(headers).not.toContain('Created by');
  });

  // Test group: role-aware actions.
  describe('role-aware actions', () => {
    // All Edit buttons in the table.
    function editButtons(element: HTMLElement): HTMLButtonElement[] {
      // Gives back [...element.querySelectorAll('button')].filter(.
      return [...element.querySelectorAll('button')].filter(
        (b) => b.textContent?.trim() === 'Edit',
      );
    }

    it('gives assigners an Edit action per row that emits the task', async () => {
      // Local value task: aTask({ id: 7, title: 'Deck' })
      const task = aTask({ id: 7, title: 'Deck' });
      // Local value element: await render([task], true)
      const element = await render([task], true);
      // Collect what the component emits when Edit is clicked.
      const edited: TaskSummary[] = [];
      // Call subscribe on fixture.componentInstance.edit.
      fixture.componentInstance.edit.subscribe((t) => edited.push(t));

      // Local value [edit]: editButtons(element)
      const [edit] = editButtons(element);
      // The accessible name says which task the button belongs to.
      expect(edit.getAttribute('aria-label')).toBe('Edit task Deck');
      // Call click on edit.
      edit.click();

      // Checks that edited equals [task].
      expect(edited).toEqual([task]);
    });

    // Test: gives assigners a Delete action per row that emits the task.
    it('gives assigners a Delete action per row that emits the task', async () => {
      // Local value task: aTask({ id: 7, title: 'Deck' })
      const task = aTask({ id: 7, title: 'Deck' });
      // Local value element: await render([task], true)
      const element = await render([task], true);
      // Local value removed: TaskSummary[]: []
      const removed: TaskSummary[] = [];
      // Call subscribe on fixture.componentInstance.rem....
      fixture.componentInstance.remove.subscribe((t) => removed.push(t));

      // Local value remove: [...element.querySelectorAll('button')].find( ...
      const remove = [...element.querySelectorAll('button')].find(
        (b) => b.textContent?.trim() === 'Delete',
      );
      expect(remove?.getAttribute('aria-label')).toBe('Delete task Deck');
      // Call click on remove.
      remove?.click();

      // Checks that removed equals [task].
      expect(removed).toEqual([task]);
    });

    // Test: shows no edit/delete actions to assignees but lets them change status.
    it('shows no edit/delete actions to assignees but lets them change status', async () => {
      // Local value element: await render([aTask({ allowedTransitions: ['IN_PROGRESS'] }...
      const element = await render([aTask({ allowedTransitions: ['IN_PROGRESS'] })], false);

      // No Edit/Delete for assignees (the backend enforces this too)...
      expect(editButtons(element)).toEqual([]);
      // Checks that element.textContent not contains 'Delete'.
      expect(element.textContent).not.toContain('Delete');
      // ...but the status dropdown is there.
      expect(element.querySelector('app-status-select mat-select')).not.toBeNull();
      // Checks that element.querySelector('.mat-column-actions') is null.
      expect(element.querySelector('.mat-column-actions')).toBeNull();
    });
  });

  // Test: opens the details when the title is activated.
  it('opens the details when the title is activated', async () => {
    // Local value task: aTask({ id: 9, title: 'Deck' })
    const task = aTask({ id: 9, title: 'Deck' });
    // Local value element: await render([task], false)
    const element = await render([task], false);
    // Local value opened: TaskSummary[]: []
    const opened: TaskSummary[] = [];
    // Call subscribe on fixture.componentInstance.open.
    fixture.componentInstance.open.subscribe((t) => opened.push(t));

    // The title is a button named after the task.
    const title = element.querySelector('button[aria-label="Open details of Deck"]') as HTMLElement;
    // Checks that title.textContent?.trim() is 'Deck'.
    expect(title.textContent?.trim()).toBe('Deck');
    // Call click on title.
    title.click();

    // Checks that opened equals [task].
    expect(opened).toEqual([task]);
  });
});
