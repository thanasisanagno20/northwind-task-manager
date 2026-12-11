import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { SessionUser } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { Header } from './header';

describe('Header', () => {
  const user = signal<SessionUser | null>(null);
  const auth = { user, loadCurrentUser: vi.fn(), logout: vi.fn() };

  async function render(): Promise<HTMLElement> {
    await TestBed.configureTestingModule({
      imports: [Header],
      providers: [{ provide: AuthService, useValue: auth }],
    }).compileComponents();
    const fixture = TestBed.createComponent(Header);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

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
    expect(auth.loadCurrentUser).toHaveBeenCalledOnce();
  });

  it('logs out when Logout is clicked', async () => {
    user.set({ username: 'bob', fullName: 'Bob Brown', role: 'ASSIGNEE' });

    const element = await render();
    const button = [...element.querySelectorAll('button')].find(
      (b) => b.textContent?.trim() === 'Logout',
    );
    button?.click();

    expect(auth.logout).toHaveBeenCalledOnce();
  });
});
