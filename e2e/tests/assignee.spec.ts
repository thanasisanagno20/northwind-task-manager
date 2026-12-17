// What a team member can and cannot do (FR-30 to FR-34, FR-41, FR-42, history and comments).
import { expect, test, type Browser, type Page } from '@playwright/test';
import { chooseStatus, createTask, deleteTestTasks, login, rowOf, uniqueTitle, type User } from '../support'; // our shared test helpers

// Opens a second, completely separate browser session and signs in there.
async function sessionOf(browser: Browser, user: User): Promise<Page> {
  const context = await browser.newContext(); // a browser session with its own cookies
  const page = await context.newPage(); // a tab in that session
  await login(page, user); // sign in as this user
  return page; // the signed-in tab
}

// The titles of this test: one task for bob and one for carol.
let bobsTask: string;
let carolsTask: string; // title of carol's task
// The assigner's session prepares the data and removes it afterwards.
let lead: Page;

test.beforeEach(async ({ browser }) => { // runs before every test of this file
  lead = await sessionOf(browser, 'alice'); // the assigner's own browser session
  bobsTask = uniqueTitle('for bob'); // a new title for this run
  carolsTask = uniqueTitle('for carol'); // a new title for this run
  await createTask(lead, bobsTask, 'bob'); // create a task for bob
  await createTask(lead, carolsTask, 'carol'); // create a task for carol
});

test.afterEach(async () => { // runs after every test, also after a failed one
  await lead.goto('/tasks'); // open the application
  await deleteTestTasks(lead); // remove the tasks of the tests
  await lead.context().close(); // close the assigner's session
});

test('sees their own task but no way to create, edit, delete or filter', async ({ page }) => { // test: sees their own task but no way to create, edit, delete or filter
  await login(page, 'bob'); // sign in as bob
  await expect(rowOf(page, bobsTask)).toBeVisible(); // check: it is on screen
  // Carol's task is not in bob's list: the backend never sends it.
  await expect(rowOf(page, carolsTask)).toBeHidden();
  await expect(page.getByRole('button', { name: 'New task' })).toHaveCount(0); // check: there is none of it
  await expect(page.getByRole('button', { name: /^(Edit|Delete) task/ })).toHaveCount(0); // check: there is none of it
  await expect(page.getByTestId('assignee-filter')).toHaveCount(0); // check: there is none of it
});

test('moves a task through the allowed status flow only', async ({ page }) => { // test: moves a task through the allowed status flow only
  await login(page, 'bob'); // sign in as bob
  const select = rowOf(page, bobsTask).getByRole('combobox', { name: `Change status of ${bobsTask}` }); // the status drop-down of bob's task
  // From "To do" the only move is "In progress" (the current status is listed but disabled).
  await select.click();
  await expect(page.getByRole('option')).toHaveText(['To do (current)', 'In progress']); // check: exactly these choices are offered
  await page.keyboard.press('Escape'); // close the drop-down
  await chooseStatus(page, bobsTask, 'In progress'); // move the task to "In progress"
  await expect(rowOf(page, bobsTask)).toContainText('In progress'); // check: shows 'In progress'
  // Blocked and back again.
  await chooseStatus(page, bobsTask, 'Blocked');
  await expect(rowOf(page, bobsTask)).toContainText('Blocked'); // check: shows 'Blocked'
  await chooseStatus(page, bobsTask, 'In progress'); // move the task to "In progress"
  await chooseStatus(page, bobsTask, 'Done'); // move the task to "Done"
  // A done task has no moves left: a plain badge instead of a drop-down.
  await expect(rowOf(page, bobsTask)).toContainText('Done');
  await expect(select).toHaveCount(0); // check: there is none of it
});

test('reads the details, sees the history and adds a comment that the lead can read', async ({ page }) => { // test: reads the details, sees the history and adds a comment that the lead can read
  await login(page, 'bob'); // sign in as bob
  await chooseStatus(page, bobsTask, 'In progress'); // move the task to "In progress"
  await expect(rowOf(page, bobsTask)).toContainText('In progress'); // check: shows 'In progress'
  await page.getByRole('button', { name: `Open details of ${bobsTask}` }).click(); // open the details of the task
  const dialog = page.getByRole('dialog'); // the dialog that is open now
  // Creation and the change just made are both recorded, with who did them.
  await expect(dialog).toContainText('Created as To do');
  await expect(dialog).toContainText('To do → In progress'); // check: shows 'To do → In progress'
  await expect(dialog).toContainText('by Bob Brown'); // check: shows 'by Bob Brown'
  // Text that looks like HTML must be shown as text, never run.
  const comment = 'Waiting for the logo <img src=x onerror=alert(1)>';
  await dialog.getByLabel('Add a comment').fill(comment); // type into the field
  await dialog.getByRole('button', { name: 'Add comment' }).click(); // press "Add comment"
  await expect(dialog.locator('.comments')).toContainText(comment); // check: shows comment
  await expect(dialog.locator('.comments img')).toHaveCount(0); // check: there is none of it
  await dialog.getByRole('button', { name: 'Close' }).click(); // press "Close"
  // The assigner sees the same comment.
  await lead.goto('/tasks');
  await lead.getByRole('button', { name: `Open details of ${bobsTask}` }).click(); // open the details of the task
  await expect(lead.getByRole('dialog')).toContainText(comment); // check: shows comment
});
