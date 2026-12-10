// signal lets the test change the authentication status on demand.
import { signal } from '@angular/core';
// Angular test helpers (TestBed and friends): TestBed.
import { TestBed } from '@angular/core/testing';
// Angular router (pages and navigation): provideRouter.
import { provideRouter } from '@angular/router';
// Our own code from ./app: App.
import { App } from './app';
// Our own code from ./core/auth/auth.models: AuthStatus.
import { AuthStatus } from './core/auth/auth.models';
// Our own code from ./core/auth/auth.service: AuthService.
import { AuthService } from './core/auth/auth.service';

describe('App', () => {
  // Fake authentication status shared by the tests.
  const status = signal<AuthStatus>('ready');

  // Builds the App with a fake AuthService and an empty router, returns its HTML.
  async function render(): Promise<HTMLElement> {
    await TestBed.configureTestingModule({
      imports: [App],
      // The real AuthService would talk to Keycloak; the fake only exposes the status.
      providers: [provideRouter([]), { provide: AuthService, useValue: { status } }],
    }).compileComponents();
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('renders the router outlet when sign-in is available', async () => {
    // Normal case: the pages are shown through the router outlet.
    status.set('ready');
    const element = await render();
    expect(element.querySelector('router-outlet')).not.toBeNull();
  });

  it('explains when Keycloak cannot be reached', async () => {
    // Keycloak down: the user must see an explanation, not a blank page.
    status.set('unavailable');
    const element = await render();
    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'Sign-in is unavailable',
    );
    expect(element.querySelector('router-outlet')).toBeNull();
  });
});
