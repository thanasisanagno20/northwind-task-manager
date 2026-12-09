import { TestBed } from '@angular/core/testing';
import { OverdueBadge, PriorityBadge, StatusBadge } from './badges';

describe('badges', () => {
  it('StatusBadge carries the status as text and as a styling hook', async () => {
    const fixture = TestBed.createComponent(StatusBadge);
    fixture.componentRef.setInput('status', 'BLOCKED');
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    expect(host.textContent?.trim()).toBe('Blocked');
    expect(host.getAttribute('data-status')).toBe('BLOCKED');
  });

  it('PriorityBadge shows the priority as text', async () => {
    const fixture = TestBed.createComponent(PriorityBadge);
    fixture.componentRef.setInput('priority', 'HIGH');
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent?.trim()).toBe('High');
  });

  it('OverdueBadge says "Overdue" in words, not just colour', async () => {
    const fixture = TestBed.createComponent(OverdueBadge);
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent?.trim()).toBe('Overdue');
  });
});
