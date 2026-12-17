// What the team lead can do on the single task page (FR-20 to FR-27, FR-45).
import { expect, test } from '@playwright/test';
import { FULL_NAMES, chooseStatus, createTask, dateFromToday, deleteTestTasks, login, rowOf, uniqueTitle } from '../support'; // our shared test helpers

// Every test starts signed in as the assigner.
test.beforeEach(async ({ page }) => {
  await login(page, 'alice'); // sign in as alice
});

// Whatever happened, remove the tasks the test created.
test.afterEach(async ({ page }) => {
  // Reload first so that an open dialog of a failed test does not block the buttons.
  await page.goto('/tasks');
  await deleteTestTasks(page); // remove the tasks of the tests
});

test('creates a task that starts as "To do" at the top of the list', async ({ page }) => { // test: creates a task that starts as "To do" at the top of the list
  const title = uniqueTitle('create'); // a new title for this run
  await createTask(page, title, 'bob', { priority: 'High' }); // create a task for bob
  // Newest first: the new task is the first row.
  const first = page.locator('tr[data-task-id]').first();
  await expect(first).toContainText(title); // check: shows title
  await expect(first).toContainText('To do'); // check: shows 'To do'
  await expect(first).toContainText('High'); // check: shows 'High'
  await expect(first).toContainText(FULL_NAMES.bob); // check: shows FULL_NAMES.bob
  await expect(first).toContainText(FULL_NAMES.alice); // check: shows FULL_NAMES.alice
});

test('shows the validation messages of an empty form', async ({ page }) => { // test: shows the validation messages of an empty form
  await page.getByRole('button', { name: 'New task' }).click(); // press "New task"
  const dialog = page.getByRole('dialog'); // the dialog that is open now
  // Submitting without input marks the required fields.
  await dialog.getByRole('button', { name: 'Create task' }).click();
  await expect(dialog.locator('mat-error').first()).toBeVisible(); // check: it is on screen
  // The dialog stays open; Cancel leaves without saving.
  await dialog.getByRole('button', { name: 'Cancel' }).click();
  await expect(dialog).toBeHidden(); // check: it is gone from the screen
});

test('edits a task and gives it to someone else', async ({ page }) => { // test: edits a task and gives it to someone else
  const title = uniqueTitle('edit'); // a new title for this run
  await createTask(page, title, 'bob'); // create a task for bob
  await page.getByRole('button', { name: `Edit task ${title}` }).click(); // press "Edit" on that row
  const dialog = page.getByRole('dialog'); // the dialog that is open now
  // Wait until the form is filled with the loaded task before changing it.
  await expect(dialog.getByLabel('Title')).toHaveValue(title);
  await dialog.getByRole('combobox', { name: 'Assignee' }).click(); // open the drop-down
  await page.getByRole('option', { name: FULL_NAMES.carol }).click(); // pick that entry of the drop-down
  await dialog.getByRole('button', { name: 'Save changes' }).click(); // press "Save changes"
  await expect(dialog).toBeHidden(); // check: it is gone from the screen
  await expect(rowOf(page, title)).toContainText(FULL_NAMES.carol); // check: shows FULL_NAMES.carol
});

test('marks a task with a past due date as overdue until it is done', async ({ page }) => { // test: marks a task with a past due date as overdue until it is done
  const title = uniqueTitle('overdue'); // a new title for this run
  await createTask(page, title, 'bob', { dueInDays: -2 }); // create a task for bob
  await expect(rowOf(page, title)).toContainText('Overdue'); // check: shows 'Overdue'
  // The assigner may jump from "To do" straight to "Done"; a done task is never overdue.
  await chooseStatus(page, title, 'Done');
  await expect(rowOf(page, title)).not.toContainText('Overdue'); // check: the text 'Overdue' is gone
});

test('filters by status and by assignee in the backend', async ({ page }) => { // test: filters by status and by assignee in the backend
  const title = uniqueTitle('filter'); // a new title for this run
  await createTask(page, title, 'carol', { dueInDays: 3 }); // create a task for carol
  // Watch the request the filter sends: the filtering must happen on the server.
  const byAssignee = page.waitForRequest((request) => request.url().includes('assigneeId='));
  await page.getByTestId('assignee-filter').click(); // open the assignee filter
  await page.getByRole('option', { name: FULL_NAMES.carol }).click(); // pick that entry of the drop-down
  await byAssignee; // the filtered request was sent to the server
  await expect(rowOf(page, title)).toBeVisible(); // check: it is on screen
  // Adding a status filter that does not match hides the task.
  const byStatus = page.waitForRequest((request) => request.url().includes('status=DONE'));
  await page.getByTestId('status-filter').click(); // open the status filter
  await page.getByRole('option', { name: 'Done', exact: true }).click(); // pick that entry of the drop-down
  await byStatus; // the filtered request was sent to the server
  await expect(rowOf(page, title)).toBeHidden(); // check: it is gone from the screen
  // Clearing brings everything back.
  await page.getByRole('button', { name: 'Clear filters' }).click();
  await expect(rowOf(page, title)).toBeVisible(); // check: it is on screen
});

test('asks before deleting and then removes the task', async ({ page }) => { // test: asks before deleting and then removes the task
  const title = uniqueTitle('delete'); // a new title for this run
  await createTask(page, title, 'dave', { dueInDays: 1 }); // create a task for dave
  // Cancel keeps the task.
  await page.getByRole('button', { name: `Delete task ${title}` }).click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Cancel' }).click(); // answer with Cancel: nothing changes
  await expect(rowOf(page, title)).toBeVisible(); // check: it is on screen
  // Confirm removes it.
  await page.getByRole('button', { name: `Delete task ${title}` }).click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Delete' }).click(); // press "Delete"
  await expect(rowOf(page, title)).toBeHidden(); // check: it is gone from the screen
});
