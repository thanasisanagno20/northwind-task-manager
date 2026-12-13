// Settings for taking the pictures of the user manual (`npm run manual-screenshots`); not part of the tests.
import { defineConfig } from '@playwright/test';
import base from './playwright.config'; // the settings of the tests, reused here

export default defineConfig(base, { // start from the test settings and override a few
  // Only the screenshot script lives here.
  testDir: './screenshots',
  // Every picture has the same size, so the manual looks consistent.
  use: { viewport: { width: 1280, height: 800 } },
});
