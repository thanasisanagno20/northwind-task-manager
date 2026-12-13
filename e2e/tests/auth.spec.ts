// Sign-in and sign-out through the real Keycloak pages (FR-01 to FR-05, SEC-07).
import { expect, test } from '@playwright/test';
import { FULL_NAMES, login } from '../support';

test('a visitor is sent to the Keycloak login page with a PKCE challenge', async ({ page }) => {
  // Remember the address of the authorization request that the app sends.
  const authorization = page.waitForRequest((request) => request.url().includes('/protocol/openid-connect/auth'));
  // Open the protected page without being signed in.
  await page.goto('/tasks');
  // Authorization Code flow with the S256 challenge: the password never passes through our application.
  const url = new URL((await authorization).url());
  expect(url.searchParams.get('response_type')).toBe('code');
  expect(url.searchParams.get('code_challenge_method')).toBe('S256');
  // The login form of Keycloak is on screen.
  await expect(page.locator('#kc-login')).toBeVisible();
});

test('the assigner sees their name, role and all tasks', async ({ page }) => {
  await login(page, 'alice');
  await expect(page.getByTestId('current-user')).toContainText('Assigner');
  await expect(page.getByRole('heading', { name: 'All tasks' })).toBeVisible();
});

for (const user of ['bob', 'carol', 'dave'] as const) {
  test(`${user} signs in as an assignee and sees only their own tasks`, async ({ page }) => {
    await login(page, user);
    await expect(page.getByTestId('current-user')).toContainText('Assignee');
    await expect(page.getByRole('heading', { name: 'My tasks' })).toBeVisible();
    // Wait for the rows, then check the assignee column of each one.
    const assignees = page.locator('tr[data-task-id] td.mat-column-assignee');
    await expect(assignees.first()).toBeVisible();
    for (const name of await assignees.allTextContents()) {
      expect(name.trim()).toBe(FULL_NAMES[user]);
    }
  });
}

test('logout ends the session', async ({ page }) => {
  await login(page, 'alice');
  await page.getByRole('button', { name: 'Logout' }).click();
  // Opening the app again must ask for the password: the Keycloak session is gone too.
  await page.goto('/tasks');
  await expect(page.locator('#kc-login')).toBeVisible();
});
