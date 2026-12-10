// Harnesses drive Material components like a user would.
import { HarnessLoader } from '@angular/cdk/testing';
// Angular CDK harness loader for TestBed: TestbedHarnessEnvironment.
import { TestbedHarnessEnvironment } from '@angular/cdk/testing/testbed';
// Angular test helpers (TestBed and friends): ComponentFixture, TestBed.
import { ComponentFixture, TestBed } from '@angular/core/testing';
// Angular Material select test harness: MatSelectHarness.
import { MatSelectHarness } from '@angular/material/select/testing';
// Our own code from ../../core/api/models: TaskFilter.
import { TaskFilter } from '../../core/api/models';
// Our own code from ../../../testing/fixtures: BOB, CAROL.
import { BOB, CAROL } from '../../../testing/fixtures';
// Our own code from ./task-filters: TaskFilters.
import { TaskFilters } from './task-filters';

describe('TaskFilters', () => {
  // Component, harness finder, and every filter value the component emitted.
  let fixture: ComponentFixture<TaskFilters>;
  let loader: HarnessLoader;
  let emitted: TaskFilter[];

  // Fresh component before every test, with two assignees to choose from.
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
    // Find the status dropdown by its test id, then open it.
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

    // at(-1) = the last emitted value.
    expect(emitted.at(-1)).toEqual({ status: 'BLOCKED' });
  });

  it('keeps the other filter when choosing an assignee', async () => {
    // Start with a status filter already active.
    fixture.componentRef.setInput('filter', { status: 'TODO' });
    await fixture.whenStable();
    const select = await loader.getHarness(
      MatSelectHarness.with({ selector: '[data-testid="assignee-filter"]' }),
    );

    await select.open();
    await select.clickOptions({ text: 'Carol Clark' });

    // Both filters are present: picking an assignee must not erase the status.
    expect(emitted.at(-1)).toEqual({ status: 'TODO', assigneeId: CAROL.id });
  });

  it('disables the assignee filter when the list is unavailable', async () => {
    // Simulate that loading the assignees failed.
    fixture.componentRef.setInput('assigneesUnavailable', true);
    await fixture.whenStable();
    const select = await loader.getHarness(
      MatSelectHarness.with({ selector: '[data-testid="assignee-filter"]' }),
    );

    expect(await select.isDisabled()).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Assignee list unavailable');
  });
});
