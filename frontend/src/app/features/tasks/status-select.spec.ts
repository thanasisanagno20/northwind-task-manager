// Harnesses let tests drive Material components the way a user would (open, click an option) without knowing their internal HTML.
import { HarnessLoader } from '@angular/cdk/testing';
// Angular CDK harness loader for TestBed: TestbedHarnessEnvironment.
import { TestbedHarnessEnvironment } from '@angular/cdk/testing/testbed';
// Angular test helpers (TestBed and friends): ComponentFixture, TestBed.
import { ComponentFixture, TestBed } from '@angular/core/testing';
// Angular Material select test harness: MatSelectHarness.
import { MatSelectHarness } from '@angular/material/select/testing';
// Our own code from ../../core/api/models: TaskStatus.
import { TaskStatus } from '../../core/api/models';
// Our own code from ./status-select: StatusSelect.
import { StatusSelect } from './status-select';

// Test group: StatusSelect.
describe('StatusSelect', () => {
  // The component under test, a finder for Material harnesses, and every status the component emitted.
  let fixture: ComponentFixture<StatusSelect>;
  // Variable loader (HarnessLoader), filled in before each test.
  let loader: HarnessLoader;
  // Variable emitted (TaskStatus[]), filled in before each test.
  let emitted: TaskStatus[];

  // Creates the component with the given inputs and records its output events.
  async function render(status: TaskStatus, allowed: TaskStatus[]): Promise<void> {
    // Call configureTestingModule on TestBed.
    await TestBed.configureTestingModule({ imports: [StatusSelect] }).compileComponents();
    // Set fixture to TestBed.createComponent(StatusSelect).
    fixture = TestBed.createComponent(StatusSelect);
    // Call setInput on fixture.componentRef.
    fixture.componentRef.setInput('status', status);
    // Call setInput on fixture.componentRef.
    fixture.componentRef.setInput('allowedTransitions', allowed);
    // Call setInput on fixture.componentRef.
    fixture.componentRef.setInput('label', 'Change status of Deck');
    // Set emitted to [].
    emitted = [];
    // Call subscribe on fixture.componentInstance.sta....
    fixture.componentInstance.statusChange.subscribe((s) => emitted.push(s));
    // Set loader to TestbedHarnessEnvironment.loader(fixtur....
    loader = TestbedHarnessEnvironment.loader(fixture);
    // Wait for the component to render and finish async work.
    await fixture.whenStable();
  }

  // Test: offers only the allowed transitions next to the current status.
  it('offers only the allowed transitions next to the current status', async () => {
    // Call render.
    await render('IN_PROGRESS', ['DONE', 'BLOCKED']);
    // Local value select: await loader.getHarness(MatSelectHarness)
    const select = await loader.getHarness(MatSelectHarness);

    // Open the dropdown and read its options (text and whether each is disabled).
    await select.open();
    // Local value options: await select.getOptions()
    const options = await select.getOptions();
    // Local value texts: await Promise.all(options.map((o) => o.getText()))
    const texts = await Promise.all(options.map((o) => o.getText()));
    // Local value disabled: await Promise.all(options.map((o) => o.isDisabled()))
    const disabled = await Promise.all(options.map((o) => o.isDisabled()));

    // The current status first (disabled), then only the two allowed moves.
    expect(texts).toEqual(['In progress (current)', 'Done', 'Blocked']);
    // Checks that disabled equals [true, false, false].
    expect(disabled).toEqual([true, false, false]);
    // A move that is not allowed must not be offered at all.
    expect(texts).not.toContain('To do');
  });

  // Test: emits the chosen status and keeps showing the server status.
  it('emits the chosen status and keeps showing the server status', async () => {
    // Call render.
    await render('TODO', ['IN_PROGRESS']);
    // Local value select: await loader.getHarness(MatSelectHarness)
    const select = await loader.getHarness(MatSelectHarness);

    // Call open on select.
    await select.open();
    // Call clickOptions on select.
    await select.clickOptions({ text: 'In progress' });

    // The choice is reported upward...
    expect(emitted).toEqual(['IN_PROGRESS']);
    // ...but the control keeps the server's status until the page reloads.
    expect(await select.getValueText()).toBe('To do');
  });

  // Test: is a plain badge when no transition is allowed.
  it('is a plain badge when no transition is allowed', async () => {
    // No allowed transitions (for example an assignee looking at a DONE task).
    await render('DONE', []);

    // No dropdown exists, only the text.
    expect(await loader.getAllHarnesses(MatSelectHarness)).toEqual([]);
    // Checks that fixture.nativeElement.textContent contains 'Done'.
    expect(fixture.nativeElement.textContent).toContain('Done');
  });

  // Test: has an accessible name.
  it('has an accessible name', async () => {
    // Call render.
    await render('TODO', ['IN_PROGRESS']);

    // Screen readers need a name: the aria-label passed in as an input.
    const host = fixture.nativeElement.querySelector('mat-select') as HTMLElement;
    // Checks that host.getAttribute('aria-label') is 'Change status of Deck'.
    expect(host.getAttribute('aria-label')).toBe('Change status of Deck');
  });
});
