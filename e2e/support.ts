// Shared helpers of the end-to-end tests: passwords, sign-in through the real Keycloak page, and task actions.
import { execFileSync } from 'node:child_process';
import path from 'node:path'; // builds file paths
import { expect, type Locator, type Page } from '@playwright/test'; // the Playwright test functions

// The demo users that the realm file creates.
export type User = 'alice' | 'bob' | 'carol' | 'dave';

// The names the application shows for them.
export const FULL_NAMES: Record<User, string> = {
  alice: 'Alice Anderson', // the assigner
  bob: 'Bob Brown', // an assignee
  carol: 'Carol Clark', // an assignee
  dave: 'Dave Davis', // an assignee
};

// Every task a test creates starts with this prefix, so leftovers can be recognised and deleted.
export const PREFIX = 'E2E ';

// A title that is different on every run, so an old leftover can never make a test pass by accident.
export const uniqueTitle = (name: string): string => `${PREFIX}${name} ${Date.now()}`;

// Reads a demo password: from an environment variable if given, otherwise from the secret file in the container.
function passwordOf(user: User): string {
  // e.g. NORTHWIND_ALICE_PASSWORD
  const fromEnv = process.env[`NORTHWIND_${user.toUpperCase()}_PASSWORD`];
  // An explicitly given password wins.
  if (fromEnv) return fromEnv;
  // Ask the keycloak container for the generated file; the repository root holds docker-compose.yml.
  return execFileSync('docker', ['compose', 'exec', '-T', 'keycloak', 'cat', `/secrets/demo_${user}_password`], {
    cwd: path.resolve(__dirname, '..'), // run the command in the repository root
    encoding: 'utf8', // return text, not bytes
  }).trim(); // remove the trailing newline
}

// Signs in the way a person does: open the app, land on Keycloak's login page, type, press the button.
export async function login(page: Page, user: User): Promise<void> {
  // The app redirects to Keycloak because nobody is signed in yet.
  await page.goto('/');
  // Fill Keycloak's login form.
  await page.locator('#username').fill(user);
  await page.locator('#password').fill(passwordOf(user)); // the password of this installation
  // Submit it.
  await page.locator('#kc-login').click();
  // Back in the application: the header shows who is signed in.
  await expect(page.getByTestId('current-user')).toContainText(FULL_NAMES[user]);
}

// The table row of a task, found by its title button.
export const rowOf = (page: Page, title: string): Locator =>
  page.locator('tr[data-task-id]').filter({ has: page.getByRole('button', { name: `Open details of ${title}`, exact: true }) }); // the table row that contains this title

// Today plus `days` in the YYYY-MM-DD form that the date field expects (negative = in the past).
export function dateFromToday(days: number): string {
  // Start from now and move the calendar day.
  const date = new Date();
  date.setDate(date.getDate() + days); // move by that many days
  // en-CA writes dates as YYYY-MM-DD; the business time zone is the one the backend uses.
  return date.toLocaleDateString('en-CA', { timeZone: 'Europe/Athens' });
}

// Creates a task through the "New task" dialog (assigner only).
export async function createTask(page: Page, title: string, assignee: User, options: { dueInDays?: number; priority?: 'Low' | 'Medium' | 'High' } = {}): Promise<void> {
  // The dialog loads the assignable users; until they arrive its drop-down cannot open, so watch for the answer.
  const assignees = page.waitForResponse((response) => response.url().endsWith('/api/users/assignees'));
  // Open the dialog.
  await page.getByRole('button', { name: 'New task' }).click();
  await assignees; // the user list has arrived
  const dialog = page.getByRole('dialog'); // the dialog that is open now
  // Fill the fields.
  await dialog.getByLabel('Title').fill(title);
  await dialog.getByLabel('Description').fill('Created by the end-to-end tests.'); // type into the field
  await dialog.getByLabel('Due date').fill(dateFromToday(options.dueInDays ?? 7)); // type into the field
  // Choose the priority from its drop-down.
  await dialog.getByRole('combobox', { name: 'Priority' }).click();
  await page.getByRole('option', { name: options.priority ?? 'Medium' }).click(); // pick that entry of the drop-down
  // Choose the assignee from its drop-down.
  await dialog.getByRole('combobox', { name: 'Assignee' }).click();
  await page.getByRole('option', { name: FULL_NAMES[assignee] }).click(); // pick that entry of the drop-down
  // Save and wait until the dialog closed and the new row is there.
  await dialog.getByRole('button', { name: 'Create task' }).click();
  await expect(dialog).toBeHidden(); // check: it is gone from the screen
  await expect(rowOf(page, title)).toBeVisible(); // check: it is on screen
}

// Changes a task's status with the drop-down in its row, and returns only when the list was loaded again.
export async function chooseStatus(page: Page, title: string, status: string): Promise<void> {
  // A drop-down panel of an earlier choice may still be fading out; wait until none is left.
  await expect(page.getByRole('listbox')).toHaveCount(0);
  await rowOf(page, title).getByRole('combobox', { name: `Change status of ${title}` }).click(); // open the drop-down
  // After the change the page reads the list again; start listening before the click that causes it.
  const reloaded = page.waitForResponse((response) => response.request().method() === 'GET' && new URL(response.url()).pathname === '/api/tasks');
  await page.getByRole('option', { name: status, exact: true }).click(); // pick that entry of the drop-down
  // Only when the list arrived is the row up to date and safe to use again.
  await reloaded;
  await expect(page.getByRole('listbox')).toHaveCount(0); // check: there is none of it
}

// Deletes every task left by the tests (signed in as the assigner).
export async function deleteTestTasks(page: Page): Promise<void> {
  // Wait for the list to arrive before counting rows.
  await expect(page.locator('tr[data-task-id]').first().or(page.locator('.state.empty'))).toBeVisible();
  // All delete buttons of test tasks; their accessible name contains the title.
  const buttons = page.getByRole('button', { name: new RegExp(`^Delete task ${PREFIX}`) });
  // Delete them one by one until none is left.
  for (let left = await buttons.count(); left > 0; left--) {
    await buttons.first().click(); // press the first remaining "Delete"
    // Confirm in the dialog.
    await page.getByRole('alertdialog').getByRole('button', { name: 'Delete' }).click();
    // The row disappears after the list reloaded.
    await expect(buttons).toHaveCount(left - 1);
  }
}
