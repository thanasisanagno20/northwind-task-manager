// Angular core: Injectable, inject.
import { Injectable, inject } from '@angular/core';
// Angular Material's small pop-up message at the bottom of the screen.
import { MatSnackBar } from '@angular/material/snack-bar';

/**
 * Short, non-blocking messages (Material snack bar, announced by screen readers through its live
 * region). Wrapped so components and interceptors do not depend on Material directly and tests can
 * assert on plain method calls.
 */
@Injectable({ providedIn: 'root' })
// Declares the class Notifier.
export class Notifier {
  // Property snackBar: inject(MatSnackBar).
  private readonly snackBar = inject(MatSnackBar);

  // A normal message: disappears after 4 seconds; the "Dismiss" button closes it earlier.
  info(message: string): void {
    // Call open on this.snackBar.
    this.snackBar.open(message, 'Dismiss', { duration: 4000 });
  }

  // An error message: stays 8 seconds, and "assertive" makes screen readers announce it immediately.
  error(message: string): void {
    // Call open on this.snackBar.
    this.snackBar.open(message, 'Dismiss', { duration: 8000, politeness: 'assertive' });
  }
}
