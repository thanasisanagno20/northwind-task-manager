import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth/auth.service';

/** Application shell: hosts the single routed page, or explains that sign-in is unavailable. */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (auth.status() === 'unavailable') {
      <main class="unavailable" role="alert">
        <h1>Sign-in is unavailable</h1>
        <p>The login service could not be reached. Please try again in a moment.</p>
        <button type="button" (click)="reload()">Try again</button>
      </main>
    } @else {
      <router-outlet />
    }
  `,
  styles: `
    .unavailable {
      max-width: 40rem;
      margin: 4rem auto;
      padding: 0 1rem;
    }
  `,
})
export class App {
  protected readonly auth = inject(AuthService);

  protected reload(): void {
    location.reload();
  }
}
