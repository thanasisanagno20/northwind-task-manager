// Angular router (pages and navigation): Routes.
import { Routes } from '@angular/router';
// Guard: only lets logged-in users reach the page.
import { authGuard } from './core/auth/auth.guard';

/** One routed page (FR-05); login happens on Keycloak, everything else is a dialog. */
export const routes: Routes = [
  // The empty address "/" goes to /tasks. pathMatch 'full' means the whole path must be empty.
  { path: '', pathMatch: 'full', redirectTo: 'tasks' },
  {
    path: 'tasks',
    // Runs before the page opens; if the user is not logged in, they are sent to Keycloak instead.
    canActivate: [authGuard],
    // Browser tab title for this page.
    title: 'Tasks · Northwind Task Manager',
    // Lazy loading: the page's code is downloaded only when the route is first visited.
    loadComponent: () => import('./features/tasks/task-list-page').then((m) => m.TaskListPage),
  },
  // Any unknown address ("**") also goes to /tasks.
  { path: '**', redirectTo: 'tasks' },
];
