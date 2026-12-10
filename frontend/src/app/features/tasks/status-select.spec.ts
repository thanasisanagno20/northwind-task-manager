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

describe('StatusSelect', () => {
  // The component under test, a finder for Material harnesses, and every status the component emitted.
  let fixture: ComponentFixture<StatusSelect>;
  let loader: HarnessLoader;
  let emitted: TaskStatus[];

  // Creates the component with the given inputs and records its output events.
  async function render(status: TaskStatus, allowed: TaskStatus[]): Promise<void> {
    await TestBed.configureTestingModule({ imports: [StatusSelect] }).compileComponents();
    fixture = TestBed.createComponent(StatusSelect);
    fixture.componentRef.setInput('status', status);
    fixture.componentRef.setInput('allowedTransitions', allowed);
    fixture.componentRef.setInput('label', 'Change status of Deck');
    emitted = [];
    fixture.componentInstance.statusChange.subscribe((s) => emitted.push(s));
    loader = TestbedHarnessEnvironment.loader(fixture);
    await fixture.whenStable();
  }

  it('offers only the allowed transitions next to the current status', async () => {
    await render('IN_PROGRESS', ['DONE', 'BLOCKED']);
    const select = await loader.getHarness(MatSelectHarness);

    // Open the dropdown and read its options (text and whether each is disabled).
    await select.open();
    const options = await select.getOptions();
    const texts = await Promise.all(options.map((o) => o.getText()));
    const disabled = await Promise.all(options.map((o) => o.isDisabled()));

    // The current status first (disabled), then only the two allowed moves.
    expect(texts).toEqual(['In progress (current)', 'Done', 'Blocked']);
    expect(disabled).toEqual([true, false, false]);
    // A move that is not allowed must not be offered at all.
    expect(texts).not.toContain('To do');
  });

  it('emits the chosen status and keeps showing the server status', async () => {
    await render('TODO', ['IN_PROGRESS']);
    const select = await loader.getHarness(MatSelectHarness);

    await select.open();
    await select.clickOptions({ text: 'In progress' });

    // The choice is reported upward...
    expect(emitted).toEqual(['IN_PROGRESS']);
    // ...but the control keeps the server's status until the page reloads.
    expect(await select.getValueText()).toBe('To do');
  });

  it('is a plain badge when no transition is allowed', async () => {
    // No allowed transitions (for example an assignee looking at a DONE task).
    await render('DONE', []);

    // No dropdown exists, only the text.
    expect(await loader.getAllHarnesses(MatSelectHarness)).toEqual([]);
    expect(fixture.nativeElement.textContent).toContain('Done');
  });

  it('has an accessible name', async () => {
    await render('TODO', ['IN_PROGRESS']);

    // Screen readers need a name: the aria-label passed in as an input.
    const host = fixture.nativeElement.querySelector('mat-select') as HTMLElement;
    expect(host.getAttribute('aria-label')).toBe('Change status of Deck');
  });
});
