import { HarnessLoader } from '@angular/cdk/testing';
import { TestbedHarnessEnvironment } from '@angular/cdk/testing/testbed';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatSelectHarness } from '@angular/material/select/testing';
import { TaskStatus } from '../../core/api/models';
import { StatusSelect } from './status-select';

describe('StatusSelect', () => {
  let fixture: ComponentFixture<StatusSelect>;
  let loader: HarnessLoader;
  let emitted: TaskStatus[];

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

    await select.open();
    const options = await select.getOptions();
    const texts = await Promise.all(options.map((o) => o.getText()));
    const disabled = await Promise.all(options.map((o) => o.isDisabled()));

    expect(texts).toEqual(['In progress (current)', 'Done', 'Blocked']);
    expect(disabled).toEqual([true, false, false]);
    expect(texts).not.toContain('To do');
  });

  it('emits the chosen status and keeps showing the server status', async () => {
    await render('TODO', ['IN_PROGRESS']);
    const select = await loader.getHarness(MatSelectHarness);

    await select.open();
    await select.clickOptions({ text: 'In progress' });

    expect(emitted).toEqual(['IN_PROGRESS']);
    expect(await select.getValueText()).toBe('To do');
  });

  it('is a plain badge when no transition is allowed', async () => {
    await render('DONE', []);

    expect(await loader.getAllHarnesses(MatSelectHarness)).toEqual([]);
    expect(fixture.nativeElement.textContent).toContain('Done');
  });

  it('has an accessible name', async () => {
    await render('TODO', ['IN_PROGRESS']);

    const host = fixture.nativeElement.querySelector('mat-select') as HTMLElement;
    expect(host.getAttribute('aria-label')).toBe('Change status of Deck');
  });
});
