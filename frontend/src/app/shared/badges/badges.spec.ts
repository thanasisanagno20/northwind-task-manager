// TestBed builds components for tests, like a tiny Angular app.
import { TestBed } from '@angular/core/testing';
// Our own code from ./badges: OverdueBadge, PriorityBadge, StatusBadge.
import { OverdueBadge, PriorityBadge, StatusBadge } from './badges';

describe('badges', () => {
  it('StatusBadge carries the status as text and as a styling hook', async () => {
    // Create the component and give it its required input.
    const fixture = TestBed.createComponent(StatusBadge);
    fixture.componentRef.setInput('status', 'BLOCKED');
    // Wait until Angular has rendered.
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    // The visible text says the status in words.
    expect(host.textContent?.trim()).toBe('Blocked');
    expect(host.getAttribute('data-status')).toBe('BLOCKED');
  });

  it('PriorityBadge shows the priority as text', async () => {
    const fixture = TestBed.createComponent(PriorityBadge);
    fixture.componentRef.setInput('priority', 'HIGH');
    // (no assertion on colour: the text is what carries the meaning)
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent?.trim()).toBe('High');
  });

  it('OverdueBadge says "Overdue" in words, not just colour', async () => {
    const fixture = TestBed.createComponent(OverdueBadge);
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent?.trim()).toBe('Overdue');
  });
});
