import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { SessionUser } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { Header } from './header';

describe('Header', () => {
  // The fake signed-in user; tests set it before rendering.
  const user = signal<SessionUser | null>(null);
  // vi.fn() creates spies: functions that remember how they were called.
  const auth = { user, loadCurrentUser: vi.fn(), logout: vi.fn() };

  // Renders the header with the fake AuthService.
  async function render(): Promise<HTMLElement> {
    await TestBed.configureTestingModule({
      imports: [Header],
      providers: [{ provide: AuthService, useValue: auth }],
    }).compileComponents();
    const fixture = TestBed.createComponent(Header);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  // Reset the spies before each test so counts do not leak between tests.
  beforeEach(() => {
    auth.loadCurrentUser.mockReset();
    auth.logout.mockReset();
  });

  it('shows the full name and role label and loads /api/me', async () => {
    user.set({ username: 'alice', fullName: 'Alice Anderson', role: 'ASSIGNER' });

    const element = await render();

    const current = element.querySelector('[data-testid="current-user"]')?.textContent;
    expect(current).toContain('Alice Anderson');
    expect(current).toContain('Assigner');
    // The header must refresh the user from /api/me when it appears.
    expect(auth.loadCurrentUser).toHaveBeenCalledOnce();
  });

  it('logs out when Logout is clicked', async () => {
    user.set({ username: 'bob', fullName: 'Bob Brown', role: 'ASSIGNEE' });

    const element = await render();
    // Find the button by its visible text, as a user would.
    const button = [...element.querySelectorAll('button')].find(
      (b) => b.textContent?.trim() === 'Logout',
    );
    button?.click();

    expect(auth.logout).toHaveBeenCalledOnce();
  });
});
