import { HarnessLoader } from '@angular/cdk/testing';
import { TestbedHarnessEnvironment } from '@angular/cdk/testing/testbed';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatSelectHarness } from '@angular/material/select/testing';
import { TaskFilter } from '../../core/api/models';
import { BOB, CAROL } from '../../../testing/fixtures';
import { TaskFilters } from './task-filters';

describe('TaskFilters', () => {
  let fixture: ComponentFixture<TaskFilters>;
  let loader: HarnessLoader;
  let emitted: TaskFilter[];

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [TaskFilters] }).compileComponents();
    fixture = TestBed.createComponent(TaskFilters);
    fixture.componentRef.setInput('assignees', [BOB, CAROL]);
    emitted = [];
    fixture.componentInstance.filterChange.subscribe((f) => emitted.push(f));
    loader = TestbedHarnessEnvironment.loader(fixture);
    await fixture.whenStable();
  });

  it('offers every status and emits the chosen one', async () => {
    const select = await loader.getHarness(
      MatSelectHarness.with({ selector: '[data-testid="status-filter"]' }),
    );
    await select.open();
    const options = await select.getOptions();
    expect(await Promise.all(options.map((o) => o.getText()))).toEqual([
      'All statuses',
      'To do',
      'In progress',
      'Blocked',
      'Done',
    ]);

    await select.clickOptions({ text: 'Blocked' });

    expect(emitted.at(-1)).toEqual({ status: 'BLOCKED' });
  });

  it('keeps the other filter when choosing an assignee', async () => {
    fixture.componentRef.setInput('filter', { status: 'TODO' });
    await fixture.whenStable();
    const select = await loader.getHarness(
      MatSelectHarness.with({ selector: '[data-testid="assignee-filter"]' }),
    );

    await select.open();
    await select.clickOptions({ text: 'Carol Clark' });

    expect(emitted.at(-1)).toEqual({ status: 'TODO', assigneeId: CAROL.id });
  });

  it('disables the assignee filter when the list is unavailable', async () => {
    fixture.componentRef.setInput('assigneesUnavailable', true);
    await fixture.whenStable();
    const select = await loader.getHarness(
      MatSelectHarness.with({ selector: '[data-testid="assignee-filter"]' }),
    );

    expect(await select.isDisabled()).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Assignee list unavailable');
  });
});
