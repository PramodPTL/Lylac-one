import { Component, EventEmitter, Input, Output } from '@angular/core';

/** Shown when data could not be loaded, with a way to try again. */
@Component({
  selector: 'ngx-error-state',
  template: `
    <div class="ly-state" role="alert">
      <h2>{{ heading || ('UI.LOAD_FAILED' | translate) }}</h2>
      <p>{{ text || ('UI.LOAD_FAILED_TEXT' | translate) }}</p>
      <button *ngIf="retry.observed" type="button" nbButton size="small" status="primary" outline
        (click)="retry.emit()">{{ 'UI.RETRY' | translate }}</button>
    </div>
  `,
  styleUrls: ['./states.component.scss'],
  standalone: false,
})
export class ErrorStateComponent {
  @Input() heading: string;
  @Input() text: string;
  @Output() retry = new EventEmitter<void>();
}
