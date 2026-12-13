// Takes the screenshots of docs/user-manual.md from a freshly seeded stack. Nothing is saved or deleted:
// dialogs are opened, photographed and closed again, so the data stays as it was.
import path from 'node:path';
import { expect, test, type Page } from '@playwright/test';
import { dateFromToday, login } from '../support';

// Where the manual expects its pictures.
const DIR = path.resolve(__dirname, '../../docs/images/manual');

// Saves what is on screen, after animations have finished.
async function shot(page: Page, name: string): Promise<void> {
  await page.screenshot({ path: path.join(DIR, `${name}.png`), animations: 'disabled' });
}

// Waits until the task list has arrived.
async function listReady(page: Page): Promise<void> {
  await expect(page.locator('tr[data-task-id]').first()).toBeVisible();
}

test('sign-in page', async ({ page }) => {
  await page.goto('/');
  await expect(page.locator('#kc-login')).toBeVisible();
  await shot(page, '01-sign-in');
});

test('pages of the assigner', async ({ page }) => {
  await login(page, 'alice');
  await listReady(page);
  await shot(page, '02-all-tasks');

  // The status filter with its choices open.
  await page.getByTestId('status-filter').click();
  await expect(page.getByRole('option').first()).toBeVisible();
  await shot(page, '03-filters');
  await page.keyboard.press('Escape');
  await expect(page.getByRole('listbox')).toHaveCount(0);

  // A filled-in "New task" form, closed with Cancel.
  await page.getByRole('button', { name: 'New task' }).click();
  const form = page.getByRole('dialog');
  await form.getByLabel('Title').fill('Prepare the monthly report');
  await form.getByLabel('Description').fill('Collect the numbers of each team and summarise them on one page.');
  await form.getByLabel('Due date').fill(dateFromToday(7));
  await form.getByRole('combobox', { name: 'Assignee' }).click();
  await page.getByRole('option', { name: 'Bob Brown' }).click();
  await expect(page.getByRole('listbox')).toHaveCount(0);
  await shot(page, '04-new-task');
  await form.getByRole('button', { name: 'Cancel' }).click();
  await expect(form).toBeHidden();

  // The delete confirmation, answered with Cancel.
  await page.getByRole('button', { name: /^Delete task / }).first().click();
  await expect(page.getByRole('alertdialog')).toBeVisible();
  await shot(page, '05-delete');
  await page.getByRole('alertdialog').getByRole('button', { name: 'Cancel' }).click();
});

test('pages of an assignee', async ({ page }) => {
  await login(page, 'bob');
  await listReady(page);
  await shot(page, '06-my-tasks');

  // The choices of the status drop-down of the first task that can still move.
  await page.getByRole('combobox', { name: /^Change status of / }).first().click();
  await expect(page.getByRole('option').first()).toBeVisible();
  await shot(page, '07-change-status');
  await page.keyboard.press('Escape');
  await expect(page.getByRole('listbox')).toHaveCount(0);

  // The details of a task with its history and comments.
  await page.getByRole('button', { name: 'Open details of Prepare the Q4 sprint review deck' }).click();
  const details = page.getByRole('dialog');
  await expect(details.getByRole('heading', { name: 'Comments' })).toBeVisible();
  await expect(details.locator('.timeline li').first()).toBeVisible();
  await shot(page, '08-task-details');
});
