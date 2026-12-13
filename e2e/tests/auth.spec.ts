// Sign-in and sign-out through the real Keycloak pages (FR-01 to FR-05, SEC-07).
import { expect, test } from '@playwright/test';
import { FULL_NAMES, login } from '../support'; // our shared test helpers

test('a visitor is sent to the Keycloak login page with a PKCE challenge', async ({ page }) => { // test: a visitor is sent to the Keycloak login page with a PKCE challenge
  // Remember the address of the authorization request that the app sends.
  const authorization = page.waitForRequest((request) => request.url().includes('/protocol/openid-connect/auth'));
  // Open the protected page without being signed in.
  await page.goto('/tasks');
  // Authorization Code flow with the S256 challenge: the password never passes through our application.
  const url = new URL((await authorization).url());
  expect(url.searchParams.get('response_type')).toBe('code'); // check: the value is as expected
  expect(url.searchParams.get('code_challenge_method')).toBe('S256'); // check: the value is as expected
  // The login form of Keycloak is on screen.
  await expect(page.locator('#kc-login')).toBeVisible();
});

test('the assigner sees their name, role and all tasks', async ({ page }) => { // test: the assigner sees their name, role and all tasks
  await login(page, 'alice'); // sign in as alice
  await expect(page.getByTestId('current-user')).toContainText('Assigner'); // check: shows 'Assigner'
  await expect(page.getByRole('heading', { name: 'All tasks' })).toBeVisible(); // check: it is on screen
});

for (const user of ['bob', 'carol', 'dave'] as const) { // repeat the test for each assignee
  test(`${user} signs in as an assignee and sees only their own tasks`, async ({ page }) => { // one test per assignee
    await login(page, user); // sign in as this user
    await expect(page.getByTestId('current-user')).toContainText('Assignee'); // check: shows 'Assignee'
    await expect(page.getByRole('heading', { name: 'My tasks' })).toBeVisible(); // check: it is on screen
    // Wait for the rows, then check the assignee column of each one.
    const assignees = page.locator('tr[data-task-id] td.mat-column-assignee');
    await expect(assignees.first()).toBeVisible(); // check: it is on screen
    for (const name of await assignees.allTextContents()) { // every row of the list
      expect(name.trim()).toBe(FULL_NAMES[user]); // check: the value is as expected
    }
  });
}

test('logout ends the session', async ({ page }) => { // test: logout ends the session
  await login(page, 'alice'); // sign in as alice
  await page.getByRole('button', { name: 'Logout' }).click(); // press "Logout"
  // Opening the app again must ask for the password: the Keycloak session is gone too.
  await page.goto('/tasks');
  await expect(page.locator('#kc-login')).toBeVisible(); // check: it is on screen
});
