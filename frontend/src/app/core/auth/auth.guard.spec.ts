import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, RouterStateSnapshot } from '@angular/router';
import { authGuard } from './auth.guard';
import { AuthStatus } from './auth.models';
import { AuthService } from './auth.service';

describe('authGuard', () => {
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
    TestBed.configureTestingModule({ providers: [{ provide: AuthService, useValue: auth }] });
  });

  function runGuard(): Promise<unknown> {
    return TestBed.runInInjectionContext(() =>
      authGuard({} as ActivatedRouteSnapshot, { url: '/tasks' } as RouterStateSnapshot),
    ) as Promise<unknown>;
  }

  it('allows navigation when the user has a valid token', async () => {
    auth.ensureAuthenticated.mockResolvedValue(true);

    expect(await runGuard()).toBe(true);
    expect(auth.login).not.toHaveBeenCalled();
  });

  it('blocks navigation and redirects to Keycloak when logged out', async () => {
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
