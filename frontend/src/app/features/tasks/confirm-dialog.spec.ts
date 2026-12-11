import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { ConfirmDialog } from './confirm-dialog';

describe('ConfirmDialog', () => {
  const dialogRef = { close: vi.fn() };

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

    expect(dialogRef.close).toHaveBeenCalledWith(true);
  });

  it('closes without a result on Cancel, which receives initial focus', async () => {
    const element = await render();

    const cancel = button(element, 'Cancel');
    expect(cancel.hasAttribute('cdkFocusInitial')).toBe(true);
    cancel.click();

    expect(dialogRef.close).toHaveBeenCalledWith('');
  });
});
