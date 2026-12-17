// Playwright settings for the end-to-end UI tests (layer L5). The stack must already be running:
// `docker compose up --build --wait`, then in this folder `npm ci` and `npm test`.
import { defineConfig } from '@playwright/test';

export default defineConfig({ // the settings object Playwright reads
  // Where the test files are.
  testDir: './tests',
  // One test at a time: the tests share one database, so running them in parallel would mix their tasks.
  workers: 1,
  // In CI a forgotten `test.only` must fail the run instead of silently skipping the other tests.
  forbidOnly: !!process.env.CI,
  // No automatic retries: a test that only passes on the second try is a bug to fix, not to hide.
  retries: 0,
  // A whole test (login included) may take this long.
  timeout: 60_000,
  // Plain list in the terminal plus an HTML report that is written but never opened by itself.
  reporter: [['list'], ['html', { open: 'never' }]],
  use: { // options of every browser page
    // The public address of the application (nginx); the realm only accepts exactly this one.
    baseURL: process.env.APP_URL ?? 'http://localhost:4200',
    // Use an installed browser when asked (for example E2E_CHANNEL=msedge), otherwise Playwright's own Chromium.
    channel: process.env.E2E_CHANNEL,
    // Fixed language and time zone so dates look the same on every machine.
    locale: 'en-GB',
    timezoneId: 'Europe/Athens', // the same business time zone as the backend
    // A screenshot of the moment of failure helps to understand it.
    screenshot: 'only-on-failure',
    // Traces stay off: they would record the typed passwords into files.
    trace: 'off',
  },
});
