// Function that starts an Angular application whose root is a standalone component (no NgModule needed).
import { bootstrapApplication } from '@angular/platform-browser';
// The application-wide providers (HTTP client, router, authentication).
import { appConfig } from './app/app.config';
// The root component, shown inside <app-root> in index.html.
import { App } from './app/app';

// Start the app; if startup itself fails, print the error to the browser console instead of failing silently.
bootstrapApplication(App, appConfig).catch((err) => console.error(err));
