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

// Test group: TaskFilters.
describe('TaskFilters', () => {
  // Component, harness finder, and every filter value the component emitted.
  let fixture: ComponentFixture<TaskFilters>;
  // Variable loader (HarnessLoader), filled in before each test.
  let loader: HarnessLoader;
  // Variable emitted (TaskFilter[]), filled in before each test.
  let emitted: TaskFilter[];

  // Fresh component before every test, with two assignees to choose from.
  beforeEach(async () => {
    // Call configureTestingModule on TestBed.
    await TestBed.configureTestingModule({ imports: [TaskFilters] }).compileComponents();
    // Set fixture to TestBed.createComponent(TaskFilters).
    fixture = TestBed.createComponent(TaskFilters);
    // Call setInput on fixture.componentRef.
    fixture.componentRef.setInput('assignees', [BOB, CAROL]);
    // Set emitted to [].
    emitted = [];
    // Call subscribe on fixture.componentInstance.fil....
    fixture.componentInstance.filterChange.subscribe((f) => emitted.push(f));
    // Set loader to TestbedHarnessEnvironment.loader(fixtur....
    loader = TestbedHarnessEnvironment.loader(fixture);
    // Wait for the component to render and finish async work.
    await fixture.whenStable();
  });

  // Test: offers every status and emits the chosen one.
  it('offers every status and emits the chosen one', async () => {
    // Find the status dropdown by its test id, then open it.
    const select = await loader.getHarness(
      MatSelectHarness.with({ selector: '[data-testid="status-filter"]' }),
    );
    await select.open();
    // Local value options: await select.getOptions()
    const options = await select.getOptions();
    // Call expect.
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

  // Test: keeps the other filter when choosing an assignee.
  it('keeps the other filter when choosing an assignee', async () => {
    // Start with a status filter already active.
    fixture.componentRef.setInput('filter', { status: 'TODO' });
    // Wait for the component to render and finish async work.
    await fixture.whenStable();
    // Local value select: await loader.getHarness( ...
    const select = await loader.getHarness(
      MatSelectHarness.with({ selector: '[data-testid="assignee-filter"]' }),
    );

    await select.open();
    // Call clickOptions on select.
    await select.clickOptions({ text: 'Carol Clark' });

    // Both filters are present: picking an assignee must not erase the status.
    expect(emitted.at(-1)).toEqual({ status: 'TODO', assigneeId: CAROL.id });
  });

  // Test: disables the assignee filter when the list is unavailable.
  it('disables the assignee filter when the list is unavailable', async () => {
    // Simulate that loading the assignees failed.
    fixture.componentRef.setInput('assigneesUnavailable', true);
    // Wait for the component to render and finish async work.
    await fixture.whenStable();
    // Local value select: await loader.getHarness( ...
    const select = await loader.getHarness(
      MatSelectHarness.with({ selector: '[data-testid="assignee-filter"]' }),
    );

    expect(await select.isDisabled()).toBe(true);
    // Checks that fixture.nativeElement.textContent contains 'Assignee list unavailable'.
    expect(fixture.nativeElement.textContent).toContain('Assignee list unavailable');
  });
});
