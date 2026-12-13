// Takes the screenshots of docs/user-manual.md from a freshly seeded stack. Nothing is saved or deleted:
// dialogs are opened, photographed and closed again, so the data stays as it was.
import path from 'node:path';
import { expect, test, type Page } from '@playwright/test'; // the Playwright test functions
import { dateFromToday, login } from '../support'; // our shared test helpers

// Where the manual expects its pictures.
const DIR = path.resolve(__dirname, '../../docs/images/manual');

// Saves what is on screen, after animations have finished.
async function shot(page: Page, name: string): Promise<void> {
  await page.screenshot({ path: path.join(DIR, `${name}.png`), animations: 'disabled' }); // save the picture as a PNG file
}

// Waits until the task list has arrived.
async function listReady(page: Page): Promise<void> {
  await expect(page.locator('tr[data-task-id]').first()).toBeVisible(); // check: it is on screen
}

test('sign-in page', async ({ page }) => { // test: sign-in page
  await page.goto('/'); // open the application
  await expect(page.locator('#kc-login')).toBeVisible(); // check: it is on screen
  await shot(page, '01-sign-in'); // picture 01-sign-in
});

test('pages of the assigner', async ({ page }) => { // test: pages of the assigner
  await login(page, 'alice'); // sign in as alice
  await listReady(page); // wait for the tasks
  await shot(page, '02-all-tasks'); // picture 02-all-tasks

  // The status filter with its choices open.
  await page.getByTestId('status-filter').click();
  await expect(page.getByRole('option').first()).toBeVisible(); // check: it is on screen
  await shot(page, '03-filters'); // picture 03-filters
  await page.keyboard.press('Escape'); // close the drop-down
  await expect(page.getByRole('listbox')).toHaveCount(0); // check: there is none of it

  // A filled-in "New task" form, closed with Cancel.
  await page.getByRole('button', { name: 'New task' }).click();
  const form = page.getByRole('dialog'); // the dialog that is open now
  await form.getByLabel('Title').fill('Prepare the monthly report'); // type into the field
  await form.getByLabel('Description').fill('Collect the numbers of each team and summarise them on one page.'); // type into the field
  await form.getByLabel('Due date').fill(dateFromToday(7)); // type into the field
  await form.getByRole('combobox', { name: 'Assignee' }).click(); // open the drop-down
  await page.getByRole('option', { name: 'Bob Brown' }).click(); // pick that entry of the drop-down
  await expect(page.getByRole('listbox')).toHaveCount(0); // check: there is none of it
  await shot(page, '04-new-task'); // picture 04-new-task
  await form.getByRole('button', { name: 'Cancel' }).click(); // answer with Cancel: nothing changes
  await expect(form).toBeHidden(); // check: it is gone from the screen

  // The delete confirmation, answered with Cancel.
  await page.getByRole('button', { name: /^Delete task / }).first().click();
  await expect(page.getByRole('alertdialog')).toBeVisible(); // check: it is on screen
  await shot(page, '05-delete'); // picture 05-delete
  await page.getByRole('alertdialog').getByRole('button', { name: 'Cancel' }).click(); // answer with Cancel: nothing changes
});

test('pages of an assignee', async ({ page }) => { // test: pages of an assignee
  await login(page, 'bob'); // sign in as bob
  await listReady(page); // wait for the tasks
  await shot(page, '06-my-tasks'); // picture 06-my-tasks

  // The choices of the status drop-down of the first task that can still move.
  await page.getByRole('combobox', { name: /^Change status of / }).first().click();
  await expect(page.getByRole('option').first()).toBeVisible(); // check: it is on screen
  await shot(page, '07-change-status'); // picture 07-change-status
  await page.keyboard.press('Escape'); // close the drop-down
  await expect(page.getByRole('listbox')).toHaveCount(0); // check: there is none of it

  // The details of a task with its history and comments.
  await page.getByRole('button', { name: 'Open details of Prepare the Q4 sprint review deck' }).click();
  const details = page.getByRole('dialog'); // the dialog that is open now
  await expect(details.getByRole('heading', { name: 'Comments' })).toBeVisible(); // check: it is on screen
  await expect(details.locator('.timeline li').first()).toBeVisible(); // check: it is on screen
  await shot(page, '08-task-details'); // picture 08-task-details
});
