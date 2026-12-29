import { Component, EventEmitter, Input, Output } from '@angular/core';
import { FormBuilder, Validators } from '@angular/forms';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../../services/erp.service';

/** Sets a batch aside so that it cannot be sold, once the person has read what that means and said why. */
@Component({
  selector: 'ngx-erp-quarantine-form',
  template: `
    <form class="add-form" [formGroup]="form" (ngSubmit)="submit()">
      <p class="wide">{{ 'ERP.INV.QUARANTINE_TEXT' | translate:{ count: batch.onHand } }}</p>
      <div class="wide">
        <label for="qu-reason">{{ 'ERP.F.REASON' | translate }} *</label>
        <input id="qu-reason" nbInput fullWidth maxlength="300" formControlName="reason"
          [attr.aria-invalid]="wrong || null">
        <small class="bad" *ngIf="wrong">{{ 'PRODUCT_EDITOR.REQUIRED' | translate }}</small>
      </div>
      <p class="wide bad" role="alert" *ngIf="failure">{{ failure }}</p>
      <div class="wide actions">
        <button type="submit" nbButton size="small" status="danger"
          [disabled]="saving">{{ 'ERP.INV.QUARANTINE' | translate }}</button>
        <button type="button" nbButton size="small" [disabled]="saving"
          (click)="cancelled.emit()">{{ 'ERP.CANCEL' | translate }}</button>
      </div>
    </form>
  `,
  styleUrls: ['../../shared/erp-add-form.scss'],
  standalone: false,
})
export class ErpQuarantineFormComponent {
  /** A row of the batch list. */
  @Input() batch: any;
  @Output() saved = new EventEmitter<void>();
  @Output() cancelled = new EventEmitter<void>();

  readonly form = this.fb.group({ reason: ['', [Validators.required, Validators.pattern(/\S/)]] });
  saving = false;
  failure = '';

  constructor(private fb: FormBuilder, private erp: ErpService, private translate: TranslateService) { }

  get wrong(): boolean {
    return this.form.invalid && this.form.get('reason').touched;
  }

  submit() {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving) {
      return;
    }
    this.saving = true;
    this.failure = '';
    this.erp.putQuietly(`/inventory/batches/${this.batch.id}/status/QUARANTINED`,
      { reason: this.form.value.reason.trim() }).subscribe(() => {
      this.saving = false;
      this.saved.emit();
    }, e => {
      this.saving = false;
      this.failure = e?.error?.message || this.translate.instant('ERP.FAILED');
    });
  }
}
