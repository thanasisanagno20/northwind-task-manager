// What the team lead can do on the single task page (FR-20 to FR-27, FR-45).
import { expect, test } from '@playwright/test';
import { FULL_NAMES, chooseStatus, createTask, dateFromToday, deleteTestTasks, login, rowOf, uniqueTitle } from '../support';

// Every test starts signed in as the assigner.
test.beforeEach(async ({ page }) => {
  await login(page, 'alice');
});

// Whatever happened, remove the tasks the test created.
test.afterEach(async ({ page }) => {
  // Reload first so that an open dialog of a failed test does not block the buttons.
  await page.goto('/tasks');
  await deleteTestTasks(page);
});

test('creates a task that starts as "To do" at the top of the list', async ({ page }) => {
  const title = uniqueTitle('create');
  await createTask(page, title, 'bob', { priority: 'High' });
  // Newest first: the new task is the first row.
  const first = page.locator('tr[data-task-id]').first();
  await expect(first).toContainText(title);
  await expect(first).toContainText('To do');
  await expect(first).toContainText('High');
  await expect(first).toContainText(FULL_NAMES.bob);
  await expect(first).toContainText(FULL_NAMES.alice);
});

test('shows the validation messages of an empty form', async ({ page }) => {
  await page.getByRole('button', { name: 'New task' }).click();
  const dialog = page.getByRole('dialog');
  // Submitting without input marks the required fields.
  await dialog.getByRole('button', { name: 'Create task' }).click();
  await expect(dialog.locator('mat-error').first()).toBeVisible();
  // The dialog stays open; Cancel leaves without saving.
  await dialog.getByRole('button', { name: 'Cancel' }).click();
  await expect(dialog).toBeHidden();
});

test('edits a task and gives it to someone else', async ({ page }) => {
  const title = uniqueTitle('edit');
  await createTask(page, title, 'bob');
  await page.getByRole('button', { name: `Edit task ${title}` }).click();
  const dialog = page.getByRole('dialog');
  // Wait until the form is filled with the loaded task before changing it.
  await expect(dialog.getByLabel('Title')).toHaveValue(title);
  await dialog.getByRole('combobox', { name: 'Assignee' }).click();
  await page.getByRole('option', { name: FULL_NAMES.carol }).click();
  await dialog.getByRole('button', { name: 'Save changes' }).click();
  await expect(dialog).toBeHidden();
  await expect(rowOf(page, title)).toContainText(FULL_NAMES.carol);
});

test('marks a task with a past due date as overdue until it is done', async ({ page }) => {
  const title = uniqueTitle('overdue');
  await createTask(page, title, 'bob', { dueInDays: -2 });
  await expect(rowOf(page, title)).toContainText('Overdue');
  // The assigner may jump from "To do" straight to "Done"; a done task is never overdue.
  await chooseStatus(page, title, 'Done');
  await expect(rowOf(page, title)).not.toContainText('Overdue');
});

test('filters by status and by assignee in the backend', async ({ page }) => {
  const title = uniqueTitle('filter');
  await createTask(page, title, 'carol', { dueInDays: 3 });
  // Watch the request the filter sends: the filtering must happen on the server.
  const byAssignee = page.waitForRequest((request) => request.url().includes('assigneeId='));
  await page.getByTestId('assignee-filter').click();
  await page.getByRole('option', { name: FULL_NAMES.carol }).click();
  await byAssignee;
  await expect(rowOf(page, title)).toBeVisible();
  // Adding a status filter that does not match hides the task.
  const byStatus = page.waitForRequest((request) => request.url().includes('status=DONE'));
  await page.getByTestId('status-filter').click();
  await page.getByRole('option', { name: 'Done', exact: true }).click();
  await byStatus;
  await expect(rowOf(page, title)).toBeHidden();
  // Clearing brings everything back.
  await page.getByRole('button', { name: 'Clear filters' }).click();
  await expect(rowOf(page, title)).toBeVisible();
});

test('asks before deleting and then removes the task', async ({ page }) => {
  const title = uniqueTitle('delete');
  await createTask(page, title, 'dave', { dueInDays: 1 });
  // Cancel keeps the task.
  await page.getByRole('button', { name: `Delete task ${title}` }).click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Cancel' }).click();
  await expect(rowOf(page, title)).toBeVisible();
  // Confirm removes it.
  await page.getByRole('button', { name: `Delete task ${title}` }).click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Delete' }).click();
  await expect(rowOf(page, title)).toBeHidden();
});
