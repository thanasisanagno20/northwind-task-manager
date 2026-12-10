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

describe('authGuard', () => {
  // Fake status and a fake AuthService with spies.
  const status = signal<AuthStatus>('ready');
  const auth = {
    status,
    ensureAuthenticated: vi.fn<() => Promise<boolean>>(),
    login: vi.fn(),
  };

  beforeEach(() => {
    status.set('ready');
    auth.ensureAuthenticated.mockReset();
    auth.login.mockReset();
    // Give the guard the fake service instead of the real one.
    TestBed.configureTestingModule({ providers: [{ provide: AuthService, useValue: auth }] });
  });

  // Calls the guard function as the router would (inside an injection context, with minimal route objects).
  function runGuard(): Promise<unknown> {
    return TestBed.runInInjectionContext(() =>
      authGuard({} as ActivatedRouteSnapshot, { url: '/tasks' } as RouterStateSnapshot),
    ) as Promise<unknown>;
  }

  it('allows navigation when the user has a valid token', async () => {
    // The fake says: a valid token exists.
    auth.ensureAuthenticated.mockResolvedValue(true);

    expect(await runGuard()).toBe(true);
    expect(auth.login).not.toHaveBeenCalled();
  });

  it('blocks navigation and redirects to Keycloak when logged out', async () => {
    // The fake says: nobody is signed in.
    auth.ensureAuthenticated.mockResolvedValue(false);

    expect(await runGuard()).toBe(false);
    expect(auth.login).toHaveBeenCalledOnce();
  });

  it('does not redirect when Keycloak is unavailable (avoids a redirect loop)', async () => {
    status.set('unavailable');

    expect(await runGuard()).toBe(false);
    expect(auth.ensureAuthenticated).not.toHaveBeenCalled();
    expect(auth.login).not.toHaveBeenCalled();
  });
});
