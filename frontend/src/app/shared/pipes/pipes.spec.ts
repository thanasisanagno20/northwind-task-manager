import { TestBed } from '@angular/core/testing';
import { DueDatePipe } from './due-date.pipe';
import { PriorityLabelPipe, StatusLabelPipe } from './labels.pipe';
import { RoleLabelPipe } from './role-label.pipe';

describe('shared pipes', () => {
  it('DueDatePipe formats the calendar day without a time-zone shift', () => {
    const pipe = TestBed.runInInjectionContext(() => new DueDatePipe());

    expect(pipe.transform('2026-12-20')).toBe('20 Dec 2026');
    expect(pipe.transform('2027-01-01')).toBe('1 Jan 2027');
    expect(pipe.transform(null)).toBe('');
    expect(pipe.transform('not a date')).toBe('not a date');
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
