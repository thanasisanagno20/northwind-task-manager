// Angular test helpers (TestBed and friends): TestBed.
import { TestBed } from '@angular/core/testing';
// Our own code from ./due-date.pipe: DueDatePipe.
import { DueDatePipe } from './due-date.pipe';
// Our own code from ./labels.pipe: PriorityLabelPipe, StatusLabelPipe.
import { PriorityLabelPipe, StatusLabelPipe } from './labels.pipe';
// Our own code from ./role-label.pipe: RoleLabelPipe.
import { RoleLabelPipe } from './role-label.pipe';

describe('shared pipes', () => {
  describe('DueDatePipe', () => {
    // UTC midnight is still the previous day west of Greenwich, which is where a naive
    // `new Date('YYYY-MM-DD')` + local formatting would show the wrong day.
    beforeEach(() => vi.stubEnv('TZ', 'America/New_York'));
    afterEach(() => vi.unstubAllEnvs());

    it('formats the calendar day without a time-zone shift', () => {
      // Guard: the zone is really in effect, so the assertions below can catch a shift.
      expect(new Date('2026-12-20T00:00:00Z').getDate()).toBe(19);
      const pipe = TestBed.runInInjectionContext(() => new DueDatePipe());

      expect(pipe.transform('2026-12-20')).toBe('20 Dec 2026');
      expect(pipe.transform('2027-01-01')).toBe('1 Jan 2027');
      expect(pipe.transform(null)).toBe('');
      expect(pipe.transform('not a date')).toBe('not a date');
    });
  });

  it('StatusLabelPipe and PriorityLabelPipe produce readable text', () => {
    expect(new StatusLabelPipe().transform('IN_PROGRESS')).toBe('In progress');
    expect(new StatusLabelPipe().transform('TODO')).toBe('To do');
    expect(new PriorityLabelPipe().transform('HIGH')).toBe('High');
  });

  it('RoleLabelPipe names the role', () => {
    const pipe = new RoleLabelPipe();
    expect(pipe.transform('ASSIGNER')).toBe('Assigner');
    expect(pipe.transform('ASSIGNEE')).toBe('Assignee');
    expect(pipe.transform(null)).toBe('No role');
  });
});
