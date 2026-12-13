// What a team member can and cannot do (FR-30 to FR-34, FR-41, FR-42, history and comments).
import { expect, test, type Browser, type Page } from '@playwright/test';
import { chooseStatus, createTask, deleteTestTasks, login, rowOf, uniqueTitle, type User } from '../support';

// Opens a second, completely separate browser session and signs in there.
async function sessionOf(browser: Browser, user: User): Promise<Page> {
  const context = await browser.newContext();
  const page = await context.newPage();
  await login(page, user);
  return page;
}

// The titles of this test: one task for bob and one for carol.
let bobsTask: string;
let carolsTask: string;
// The assigner's session prepares the data and removes it afterwards.
let lead: Page;

test.beforeEach(async ({ browser }) => {
  lead = await sessionOf(browser, 'alice');
  bobsTask = uniqueTitle('for bob');
  carolsTask = uniqueTitle('for carol');
  await createTask(lead, bobsTask, 'bob');
  await createTask(lead, carolsTask, 'carol');
});

test.afterEach(async () => {
  await lead.goto('/tasks');
  await deleteTestTasks(lead);
  await lead.context().close();
});

test('sees their own task but no way to create, edit, delete or filter', async ({ page }) => {
  await login(page, 'bob');
  await expect(rowOf(page, bobsTask)).toBeVisible();
  // Carol's task is not in bob's list: the backend never sends it.
  await expect(rowOf(page, carolsTask)).toBeHidden();
  await expect(page.getByRole('button', { name: 'New task' })).toHaveCount(0);
  await expect(page.getByRole('button', { name: /^(Edit|Delete) task/ })).toHaveCount(0);
  await expect(page.getByTestId('assignee-filter')).toHaveCount(0);
});

test('moves a task through the allowed status flow only', async ({ page }) => {
  await login(page, 'bob');
  const select = rowOf(page, bobsTask).getByRole('combobox', { name: `Change status of ${bobsTask}` });
  // From "To do" the only move is "In progress" (the current status is listed but disabled).
  await select.click();
  await expect(page.getByRole('option')).toHaveText(['To do (current)', 'In progress']);
  await page.keyboard.press('Escape');
  await chooseStatus(page, bobsTask, 'In progress');
  await expect(rowOf(page, bobsTask)).toContainText('In progress');
  // Blocked and back again.
  await chooseStatus(page, bobsTask, 'Blocked');
  await expect(rowOf(page, bobsTask)).toContainText('Blocked');
  await chooseStatus(page, bobsTask, 'In progress');
  await chooseStatus(page, bobsTask, 'Done');
  // A done task has no moves left: a plain badge instead of a drop-down.
  await expect(rowOf(page, bobsTask)).toContainText('Done');
  await expect(select).toHaveCount(0);
});

test('reads the details, sees the history and adds a comment that the lead can read', async ({ page }) => {
  await login(page, 'bob');
  await chooseStatus(page, bobsTask, 'In progress');
  await expect(rowOf(page, bobsTask)).toContainText('In progress');
  await page.getByRole('button', { name: `Open details of ${bobsTask}` }).click();
  const dialog = page.getByRole('dialog');
  // Creation and the change just made are both recorded, with who did them.
  await expect(dialog).toContainText('Created as To do');
  await expect(dialog).toContainText('To do → In progress');
  await expect(dialog).toContainText('by Bob Brown');
  // Text that looks like HTML must be shown as text, never run.
  const comment = 'Waiting for the logo <img src=x onerror=alert(1)>';
  await dialog.getByLabel('Add a comment').fill(comment);
  await dialog.getByRole('button', { name: 'Add comment' }).click();
  await expect(dialog.locator('.comments')).toContainText(comment);
  await expect(dialog.locator('.comments img')).toHaveCount(0);
  await dialog.getByRole('button', { name: 'Close' }).click();
  // The assigner sees the same comment.
  await lead.goto('/tasks');
  await lead.getByRole('button', { name: `Open details of ${bobsTask}` }).click();
  await expect(lead.getByRole('dialog')).toContainText(comment);
});
