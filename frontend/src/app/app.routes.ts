import { Routes } from '@angular/router';
import { authGuard } from './core/auth/auth.guard';

/** One routed page (FR-05); login happens on Keycloak, everything else is a dialog. */
export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'tasks' },
  {
    path: 'tasks',
    canActivate: [authGuard],
    title: 'Tasks · Northwind Task Manager',
    loadComponent: () => import('./features/tasks/task-list-page').then((m) => m.TaskListPage),
  },
  { path: '**', redirectTo: 'tasks' },
];
