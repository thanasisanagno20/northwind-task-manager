// Angular core: signal.
import { signal } from '@angular/core';
// Angular test helpers (TestBed and friends): TestBed.
import { TestBed } from '@angular/core/testing';
// Angular router (pages and navigation): ActivatedRouteSnapshot, RouterStateSnapshot.
import { ActivatedRouteSnapshot, RouterStateSnapshot } from '@angular/router';
// Our own code from ./auth.guard: authGuard.
import { authGuard } from './auth.guard';
// Our own code from ./auth.models: AuthStatus.
import { AuthStatus } from './auth.models';
// Our own code from ./auth.service: AuthService.
import { AuthService } from './auth.service';

// Test group: authGuard.
describe('authGuard', () => {
  // Fake status and a fake AuthService with spies.
  const status = signal<AuthStatus>('ready');
  // Local value auth: { ...
  const auth = {
    // Item: status.
    status,
    ensureAuthenticated: vi.fn<() => Promise<boolean>>(),
    login: vi.fn(),
  };

  beforeEach(() => {
    // Call set on status.
    status.set('ready');
    // Call mockReset on auth.ensureAuthenticated.
    auth.ensureAuthenticated.mockReset();
    // Call mockReset on auth.login.
    auth.login.mockReset();
    // Give the guard the fake service instead of the real one.
    TestBed.configureTestingModule({ providers: [{ provide: AuthService, useValue: auth }] });
  });

  // Calls the guard function as the router would (inside an injection context, with minimal route objects).
  function runGuard(): Promise<unknown> {
    // Gives back TestBed.runInInjectionContext(() =>.
    return TestBed.runInInjectionContext(() =>
      authGuard({} as ActivatedRouteSnapshot, { url: '/tasks' } as RouterStateSnapshot),
    ) as Promise<unknown>;
  }

  // Test: allows navigation when the user has a valid token.
  it('allows navigation when the user has a valid token', async () => {
    // The fake says: a valid token exists.
    auth.ensureAuthenticated.mockResolvedValue(true);

    // Checks that await runGuard() is true.
    expect(await runGuard()).toBe(true);
    // Checks that auth.login not was called.
    expect(auth.login).not.toHaveBeenCalled();
  });

  // Test: blocks navigation and redirects to Keycloak when logged out.
  it('blocks navigation and redirects to Keycloak when logged out', async () => {
    // The fake says: nobody is signed in.
    auth.ensureAuthenticated.mockResolvedValue(false);

    // Checks that await runGuard() is false.
    expect(await runGuard()).toBe(false);
    // Checks that auth.login to have been called once.
    expect(auth.login).toHaveBeenCalledOnce();
  });

  // Test: does not redirect when Keycloak is unavailable (avoids a redirect loop).
  it('does not redirect when Keycloak is unavailable (avoids a redirect loop)', async () => {
    // Call set on status.
    status.set('unavailable');

    // Checks that await runGuard() is false.
    expect(await runGuard()).toBe(false);
    // Checks that auth.ensureAuthenticated not was called.
    expect(auth.ensureAuthenticated).not.toHaveBeenCalled();
    // Checks that auth.login not was called.
    expect(auth.login).not.toHaveBeenCalled();
  });
});
