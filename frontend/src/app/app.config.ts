// withFetch uses the browser's fetch API; withInterceptors lets us add code that sees every HTTP request/response.
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter } from '@angular/router';
import { routes } from './app.routes';
import { errorInterceptor } from './core/api/error.interceptor';
import { authInterceptor } from './core/auth/auth.interceptor';
import { provideAuth } from './core/auth/provide-auth';

// The list of "providers": services and settings Angular makes available to the whole application.
export const appConfig: ApplicationConfig = {
  providers: [
    // Reports uncaught errors and unhandled promise rejections to Angular's error handler.
    provideBrowserGlobalErrorListeners(),
    // HTTP client. Interceptors run in the order listed: first attach the token, then translate errors.
    provideHttpClient(withFetch(), withInterceptors([authInterceptor, errorInterceptor])),
    // Sets up login (OIDC) and runs it before the app starts.
    provideAuth(),
    // Enables navigation between pages.
    provideRouter(routes),
  ],
};
