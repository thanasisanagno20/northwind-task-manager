import { ChangeDetectionStrategy, Component, OnInit, inject } from '@angular/core';
// Angular Material components used in the template.
import { MatButtonModule } from '@angular/material/button';
import { MatToolbarModule } from '@angular/material/toolbar';
import { AuthService } from '../../core/auth/auth.service';
import { RoleLabelPipe } from '../pipes/role-label.pipe';

/** Top bar on every page: app name, signed-in user with role, and Logout (FR-03, FR-04). */
@Component({
  // Used as <app-header /> in other templates.
  selector: 'app-header',
  imports: [MatToolbarModule, MatButtonModule, RoleLabelPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <mat-toolbar class="header" role="banner">
      <span class="app-name">Northwind Task Manager</span>
      <span class="spacer"></span>
      <!-- Show the user block only while someone is signed in; "as user" names the value. -->
      @if (auth.user(); as user) {
        <span class="user" data-testid="current-user">
          <span class="name">{{ user.fullName }}</span>
          <span class="role">{{ user.role | roleLabel }}</span>
        </span>
        <!-- Logout clears the local tokens and ends the Keycloak session. -->
        <button mat-stroked-button type="button" (click)="auth.logout()">Logout</button>
      }
    </mat-toolbar>
  `,
  styles: `
    /* The bar: spacing, and colours taken from Angular Material's theme variables (--mat-sys-...). */
    .header {
      gap: 16px;
      background: var(--mat-sys-surface-container);
      border-bottom: 1px solid var(--mat-sys-outline-variant);
    }
    .app-name {
      font: var(--mat-sys-title-large);
    }
    /* An empty element that grows to push the user block to the right edge. */
    .spacer {
      flex: 1 1 auto;
    }
    .user {
      display: flex;
      flex-direction: column;
      align-items: flex-end;
      line-height: 1.2;
    }
    .name {
      font: var(--mat-sys-title-small);
    }
    .role {
      font: var(--mat-sys-body-small);
      color: var(--mat-sys-on-surface-variant);
    }
  `,
})
export class Header implements OnInit {
  protected readonly auth = inject(AuthService);

  // Runs once when the header appears: fetch the authoritative user (role) from /api/me.
  ngOnInit(): void {
    this.auth.loadCurrentUser();
  }
}
