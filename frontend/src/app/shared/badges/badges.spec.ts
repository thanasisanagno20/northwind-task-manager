// TestBed builds components for tests, like a tiny Angular app.
import { TestBed } from '@angular/core/testing';
// Our own code from ./badges: OverdueBadge, PriorityBadge, StatusBadge.
import { OverdueBadge, PriorityBadge, StatusBadge } from './badges';

// Test group: badges.
describe('badges', () => {
  // Test: StatusBadge carries the status as text and as a styling hook.
  it('StatusBadge carries the status as text and as a styling hook', async () => {
    // Create the component and give it its required input.
    const fixture = TestBed.createComponent(StatusBadge);
    // Call setInput on fixture.componentRef.
    fixture.componentRef.setInput('status', 'BLOCKED');
    // Wait until Angular has rendered.
    await fixture.whenStable();

    // Local value host: fixture.nativeElement as HTMLElement
    const host = fixture.nativeElement as HTMLElement;
    // The visible text says the status in words.
    expect(host.textContent?.trim()).toBe('Blocked');
    // Checks that host.getAttribute('data-status') is 'BLOCKED'.
    expect(host.getAttribute('data-status')).toBe('BLOCKED');
  });

  // Test: PriorityBadge shows the priority as text.
  it('PriorityBadge shows the priority as text', async () => {
    // Local value fixture: TestBed.createComponent(PriorityBadge)
    const fixture = TestBed.createComponent(PriorityBadge);
    // Call setInput on fixture.componentRef.
    fixture.componentRef.setInput('priority', 'HIGH');
    // (no assertion on colour: the text is what carries the meaning)
    await fixture.whenStable();

    // Checks that (fixture.nativeElement as HTMLElement).... is 'High'.
    expect((fixture.nativeElement as HTMLElement).textContent?.trim()).toBe('High');
  });

  // Test: OverdueBadge says .
  it('OverdueBadge says "Overdue" in words, not just colour', async () => {
    // Local value fixture: TestBed.createComponent(OverdueBadge)
    const fixture = TestBed.createComponent(OverdueBadge);
    // Wait for the component to render and finish async work.
    await fixture.whenStable();

    // Checks that (fixture.nativeElement as HTMLElement).... is 'Overdue'.
    expect((fixture.nativeElement as HTMLElement).textContent?.trim()).toBe('Overdue');
  });
});
