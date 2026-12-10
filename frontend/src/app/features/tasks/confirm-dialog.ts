// Angular core: ChangeDetectionStrategy, Component, inject.
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
// Angular Material buttons: MatButtonModule.
import { MatButtonModule } from '@angular/material/button';
// MAT_DIALOG_DATA is the token under which the opener's data is injected.
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';

// What the opener must provide: title, message and the text of the confirm button.
export interface ConfirmDialogData {
  // Field title of type string.
  readonly title: string;
  // Field message of type string.
  readonly message: string;
  // Field confirmLabel of type string.
  readonly confirmLabel: string;
}

/**
 * Yes/no confirmation for destructive actions. Closes with `true` only on confirm; Escape,
 * backdrop and Cancel close with `undefined`. Focus starts on Cancel so Enter does not delete.
 */
@Component({
  selector: 'app-confirm-dialog',
  imports: [MatDialogModule, MatButtonModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <!-- mat-dialog-title also labels the dialog for screen readers. -->
    <h2 mat-dialog-title>{{ data.title }}</h2>
    <!-- Element <mat-dialog-content> (Angular component). -->
    <mat-dialog-content>
      <!-- Element <p>. -->
      <p>{{ data.message }}</p>
    </mat-dialog-content>
    <!-- Element <mat-dialog-actions> (Angular component). -->
    <mat-dialog-actions align="end">
      <!-- mat-dialog-close closes the dialog (returns nothing); cdkFocusInitial puts the focus here first, so a
           hasty Enter cancels instead of deleting. -->
      <button mat-button type="button" mat-dialog-close cdkFocusInitial>Cancel</button>
      <!-- Closing with the value true is the only way to confirm. -->
      <button mat-flat-button type="button" class="danger" [mat-dialog-close]="true">
        <!-- Shows the value: data.confirmLabel. -->
        {{ data.confirmLabel }}
      </button>
    </mat-dialog-actions>
  `,
  // Property styles: `.
  styles: `
    /* Red button colours through Material's CSS variables. */
    .danger {
      /* Style --mat-button-filled-container-color: var(--mat-sys-error). */
      --mat-button-filled-container-color: var(--mat-sys-error);
      /* Style --mat-button-filled-label-text-color: var(--mat-sys-on-error). */
      --mat-button-filled-label-text-color: var(--mat-sys-on-error);
    }
  `,
})
// Declares the class ConfirmDialog.
export class ConfirmDialog {
  // The data passed by whoever opened the dialog.
  protected readonly data = inject<ConfirmDialogData>(MAT_DIALOG_DATA);
}
