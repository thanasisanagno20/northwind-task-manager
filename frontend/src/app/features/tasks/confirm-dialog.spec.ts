// Angular test helpers (TestBed and friends): TestBed.
import { TestBed } from '@angular/core/testing';
// Angular Material dialogs: MAT_DIALOG_DATA, MatDialogRef.
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
// Our own code from ./confirm-dialog: ConfirmDialog.
import { ConfirmDialog } from './confirm-dialog';

describe('ConfirmDialog', () => {
  // Fake MatDialogRef: a spy that records what the dialog closes with.
  const dialogRef = { close: vi.fn() };

  // Renders the dialog with fake data and the fake dialog reference.
  async function render(): Promise<HTMLElement> {
    await TestBed.configureTestingModule({
      imports: [ConfirmDialog],
      providers: [
        {
          provide: MAT_DIALOG_DATA,
          useValue: {
            title: 'Delete task?',
            message: '"Deck" will be deleted.',
            confirmLabel: 'Delete',
          },
        },
        { provide: MatDialogRef, useValue: dialogRef },
      ],
    }).compileComponents();
    const fixture = TestBed.createComponent(ConfirmDialog);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  // Finds a button by its visible text.
  function button(element: HTMLElement, text: string): HTMLButtonElement {
    return [...element.querySelectorAll('button')].find(
      (b) => b.textContent?.trim() === text,
    ) as HTMLButtonElement;
  }

  beforeEach(() => dialogRef.close.mockReset());

  it('shows the question and closes with true on confirm', async () => {
    const element = await render();

    expect(element.querySelector('h2')?.textContent).toBe('Delete task?');
    expect(element.textContent).toContain('"Deck" will be deleted.');
    button(element, 'Delete').click();

    // Only the confirm button returns true.
    expect(dialogRef.close).toHaveBeenCalledWith(true);
  });

  it('closes without a result on Cancel, which receives initial focus', async () => {
    const element = await render();

    const cancel = button(element, 'Cancel');
    // Focus starts on Cancel so a hasty Enter does not delete anything.
    expect(cancel.hasAttribute('cdkFocusInitial')).toBe(true);
    cancel.click();

    // Material's close button returns an empty value, which the page treats as "not confirmed".
    expect(dialogRef.close).toHaveBeenCalledWith('');
  });
});
