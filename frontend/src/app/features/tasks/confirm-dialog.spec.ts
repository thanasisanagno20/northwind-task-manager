// Angular test helpers (TestBed and friends): TestBed.
import { TestBed } from '@angular/core/testing';
// Angular Material dialogs: MAT_DIALOG_DATA, MatDialogRef.
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
// Our own code from ./confirm-dialog: ConfirmDialog.
import { ConfirmDialog } from './confirm-dialog';

// Test group: ConfirmDialog.
describe('ConfirmDialog', () => {
  // Fake MatDialogRef: a spy that records what the dialog closes with.
  const dialogRef = { close: vi.fn() };

  // Renders the dialog with fake data and the fake dialog reference.
  async function render(): Promise<HTMLElement> {
    // Call configureTestingModule on TestBed.
    await TestBed.configureTestingModule({
      // Components and modules this component uses in its template.
      imports: [ConfirmDialog],
      providers: [
        {
          provide: MAT_DIALOG_DATA,
          useValue: {
            // Property title: 'Delete task?'.
            title: 'Delete task?',
            message: '"Deck" will be deleted.',
            confirmLabel: 'Delete',
          },
        },
        { provide: MatDialogRef, useValue: dialogRef },
      ],
    }).compileComponents();
    // Local value fixture: TestBed.createComponent(ConfirmDialog)
    const fixture = TestBed.createComponent(ConfirmDialog);
    // Wait for the component to render and finish async work.
    await fixture.whenStable();
    // Gives back fixture.nativeElement as HTMLElement.
    return fixture.nativeElement as HTMLElement;
  }

  // Finds a button by its visible text.
  function button(element: HTMLElement, text: string): HTMLButtonElement {
    // Gives back [...element.querySelectorAll('button')].find(.
    return [...element.querySelectorAll('button')].find(
      (b) => b.textContent?.trim() === text,
    ) as HTMLButtonElement;
  }

  // Runs before every test in this group.
  beforeEach(() => dialogRef.close.mockReset());

  // Test: shows the question and closes with true on confirm.
  it('shows the question and closes with true on confirm', async () => {
    // Local value element: await render()
    const element = await render();

    // Checks that element.querySelector('h2')?.textContent is 'Delete task?'.
    expect(element.querySelector('h2')?.textContent).toBe('Delete task?');
    // Checks that element.textContent contains '"Deck" will be deleted.'.
    expect(element.textContent).toContain('"Deck" will be deleted.');
    // Call button.
    button(element, 'Delete').click();

    // Only the confirm button returns true.
    expect(dialogRef.close).toHaveBeenCalledWith(true);
  });

  // Test: closes without a result on Cancel, which receives initial focus.
  it('closes without a result on Cancel, which receives initial focus', async () => {
    // Local value element: await render()
    const element = await render();

    // Local value cancel: button(element, 'Cancel')
    const cancel = button(element, 'Cancel');
    // Focus starts on Cancel so a hasty Enter does not delete anything.
    expect(cancel.hasAttribute('cdkFocusInitial')).toBe(true);
    // Call click on cancel.
    cancel.click();

    // Material's close button returns an empty value, which the page treats as "not confirmed".
    expect(dialogRef.close).toHaveBeenCalledWith('');
  });
});
