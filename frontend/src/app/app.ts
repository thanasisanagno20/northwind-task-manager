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
    @if (auth.status() === 'unavailable') {
      <!-- role="alert": screen readers announce this message immediately. -->
      <main class="unavailable" role="alert">
        <h1>Sign-in is unavailable</h1>
        <p>The login service could not be reached. Please try again in a moment.</p>
        <button type="button" (click)="reload()">Try again</button>
      </main>
    } @else {
      <!-- Normal case: show whichever page the router selected. -->
      <router-outlet />
    }
  `,
  // Styles that apply only to this component.
  styles: `
    .unavailable {
      max-width: 40rem;
      margin: 4rem auto;
      padding: 0 1rem;
    }
  `,
})
export class App {
  // inject() asks Angular for the service instance. "protected" = usable from the template but not from outside.
  protected readonly auth = inject(AuthService);

  // Reloads the page, which retries the login service connection from the start.
  protected reload(): void {
    location.reload();
  }
}
