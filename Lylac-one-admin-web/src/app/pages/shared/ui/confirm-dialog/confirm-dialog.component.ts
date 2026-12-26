import { Component, Input } from '@angular/core';
import { NbDialogRef } from '@nebular/theme';

/** Asks before an action that is hard to undo. Open it with ConfirmService. */
@Component({
  selector: 'ngx-confirm-dialog',
  template: `
    <section class="ly-confirm" role="alertdialog" aria-modal="true"
      aria-labelledby="ly-confirm-title" aria-describedby="ly-confirm-text">
      <h2 id="ly-confirm-title">{{ heading }}</h2>
      <p id="ly-confirm-text">{{ text }}</p>
      <div class="ly-confirm-actions">
        <button type="button" nbButton ghost status="basic" (click)="ref.close(false)">
          {{ cancelLabel || ('COMMON.CANCEL' | translate) }}
        </button>
        <button type="button" nbButton [status]="danger ? 'danger' : 'primary'" (click)="ref.close(true)">
          {{ confirmLabel }}
        </button>
      </div>
    </section>
  `,
  styleUrls: ['./confirm-dialog.component.scss'],
  standalone: false,
})
export class ConfirmDialogComponent {
  @Input() heading: string;
  @Input() text: string;
  @Input() confirmLabel: string;
  @Input() cancelLabel: string;
  @Input() danger = false;

  constructor(public ref: NbDialogRef<ConfirmDialogComponent>) { }
}
