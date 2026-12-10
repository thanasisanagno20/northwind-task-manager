// OnPush: Angular re-renders this component only when its inputs or signals change (faster and more predictable).
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
// The placeholder where the current page is displayed.
import { RouterOutlet } from '@angular/router';
// Our own code from ./core/auth/auth.service: AuthService.
import { AuthService } from './core/auth/auth.service';

/** Application shell: hosts the single routed page, or explains that sign-in is unavailable. */
@Component({
  // The HTML tag name used in index.html.
  selector: 'app-root',
  // Components/directives this template uses.
  imports: [RouterOutlet],
  changeDetection: ChangeDetectionStrategy.OnPush,
  // Inline template. @if/@else is Angular's built-in conditional syntax.
  template: `
    <!-- Show this part only if auth.status() === 'unavailable'. -->
    @if (auth.status() === 'unavailable') {
      <!-- role="alert": screen readers announce this message immediately. -->
      <main class="unavailable" role="alert">
        <!-- Element <h1>. -->
        <h1>Sign-in is unavailable</h1>
        <!-- Element <p>. -->
        <p>The login service could not be reached. Please try again in a moment.</p>
        <!-- Element <button>. -->
        <button type="button" (click)="reload()">Try again</button>
      </main>
    } @else {
      <!-- Normal case: show whichever page the router selected. -->
      <router-outlet />
    }
  `,
  // Styles that apply only to this component.
  styles: `
    /* Style rule for .unavailable. */
    .unavailable {
      /* Largest width: 40rem. */
      max-width: 40rem;
      /* Space outside the box: 4rem auto. */
      margin: 4rem auto;
      /* Space inside the box: 0 1rem. */
      padding: 0 1rem;
    }
  `,
})
// Declares the class App.
export class App {
  // inject() asks Angular for the service instance. "protected" = usable from the template but not from outside.
  protected readonly auth = inject(AuthService);

  // Reloads the page, which retries the login service connection from the start.
  protected reload(): void {
    // Call reload on location.
    location.reload();
  }
}
