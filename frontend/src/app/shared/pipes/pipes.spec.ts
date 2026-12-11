// Angular test helpers (TestBed and friends): TestBed.
import { TestBed } from '@angular/core/testing';
// Our own code from ./due-date.pipe: DueDatePipe.
import { DueDatePipe } from './due-date.pipe';
// Our own code from ./labels.pipe: PriorityLabelPipe, StatusLabelPipe.
import { PriorityLabelPipe, StatusLabelPipe } from './labels.pipe';
// Our own code from ./role-label.pipe: RoleLabelPipe.
import { RoleLabelPipe } from './role-label.pipe';

// Test group: shared pipes.
describe('shared pipes', () => {
  // Test group: DueDatePipe.
  describe('DueDatePipe', () => {
    // UTC midnight is still the previous day west of Greenwich, which is where a naive
    // `new Date('YYYY-MM-DD')` + local formatting would show the wrong day.
    beforeEach(() => vi.stubEnv('TZ', 'America/New_York'));
    // Runs after every test in this group.
    afterEach(() => vi.unstubAllEnvs());

    // Test: formats the calendar day without a time-zone shift.
    it('formats the calendar day without a time-zone shift', () => {
      // Guard: the zone is really in effect, so the assertions below can catch a shift.
      expect(new Date('2026-12-20T00:00:00Z').getDate()).toBe(19);
      // Local value pipe: TestBed.runInInjectionContext(() => new DueDatePipe())
      const pipe = TestBed.runInInjectionContext(() => new DueDatePipe());

      // Checks that pipe.transform('2026-12-20') is '20 Dec 2026'.
      expect(pipe.transform('2026-12-20')).toBe('20 Dec 2026');
      // Checks that pipe.transform('2027-01-01') is '1 Jan 2027'.
      expect(pipe.transform('2027-01-01')).toBe('1 Jan 2027');
      // Checks that pipe.transform(null) is ''.
      expect(pipe.transform(null)).toBe('');
      // Checks that pipe.transform('not a date') is 'not a date'.
      expect(pipe.transform('not a date')).toBe('not a date');
    });
  });

  // Test: StatusLabelPipe and PriorityLabelPipe produce readable text.
  it('StatusLabelPipe and PriorityLabelPipe produce readable text', () => {
    // Checks that new StatusLabelPipe( transform 'IN_PROGRESS')).toBe('In prog....
    expect(new StatusLabelPipe().transform('IN_PROGRESS')).toBe('In progress');
    // Checks that new StatusLabelPipe( transform 'TODO')).toBe('To do'.
    expect(new StatusLabelPipe().transform('TODO')).toBe('To do');
    // Checks that new PriorityLabelPipe( transform 'HIGH')).toBe('High'.
    expect(new PriorityLabelPipe().transform('HIGH')).toBe('High');
  });

  // Test: RoleLabelPipe names the role.
  it('RoleLabelPipe names the role', () => {
    // Local value pipe: new RoleLabelPipe()
    const pipe = new RoleLabelPipe();
    // Checks that pipe.transform('ASSIGNER') is 'Assigner'.
    expect(pipe.transform('ASSIGNER')).toBe('Assigner');
    // Checks that pipe.transform('ASSIGNEE') is 'Assignee'.
    expect(pipe.transform('ASSIGNEE')).toBe('Assignee');
    // Checks that pipe.transform(null) is 'No role'.
    expect(pipe.transform(null)).toBe('No role');
  });
});
