import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { AuthStatus } from './core/auth/auth.models';
import { AuthService } from './core/auth/auth.service';

describe('App', () => {
  const status = signal<AuthStatus>('ready');

  async function render(): Promise<HTMLElement> {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), { provide: AuthService, useValue: { status } }],
    }).compileComponents();
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('renders the router outlet when sign-in is available', async () => {
    status.set('ready');
    const element = await render();
    expect(element.querySelector('router-outlet')).not.toBeNull();
  });

  it('explains when Keycloak cannot be reached', async () => {
    status.set('unavailable');
    const element = await render();
    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'Sign-in is unavailable',
    );
    expect(element.querySelector('router-outlet')).toBeNull();
  });
});
