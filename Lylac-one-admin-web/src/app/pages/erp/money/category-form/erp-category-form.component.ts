import { Component, EventEmitter, Input, Output } from '@angular/core';
import { FormBuilder, Validators } from '@angular/forms';
import { TranslateService } from '@ngx-translate/core';

import { asList } from '../../../shared/utils/as-list';
import { ErpService } from '../../services/erp.service';

/**
 * Adds an expense category. Its expenses go to "Other expenses" in the books unless another expense account
 * is picked, which only staff who may see the accounts can do. The API refuses a name that is taken.
 */
@Component({
  selector: 'ngx-erp-category-form',
  template: `
    <form class="add-form" [formGroup]="form" (ngSubmit)="submit()">
      <div class="wide">
        <label for="cat-name">{{ 'ERP.COL.NAME' | translate }} *</label>
        <input id="cat-name" nbInput fullWidth maxlength="80" formControlName="name"
          [attr.aria-invalid]="wrong || null">
        <small class="bad" *ngIf="wrong">{{ 'PRODUCT_EDITOR.REQUIRED' | translate }}</small>
      </div>
      <div class="wide" *ngIf="accounts.length">
        <label for="cat-account">{{ 'ERP.MON.CATEGORY_ACCOUNT' | translate }}</label>
        <select id="cat-account" formControlName="accountId">
          <option value="">{{ 'ERP.MON.CATEGORY_USUAL' | translate }}</option>
          <option *ngFor="let a of accounts" [value]="a.id">{{ a.code }} · {{ a.name }}</option>
        </select>
      </div>
      <p class="wide bad" role="alert" *ngIf="failure">{{ failure }}</p>
      <div class="wide actions">
        <button type="submit" nbButton size="small" status="primary"
          [disabled]="saving">{{ 'ERP.SAVE' | translate }}</button>
        <button type="button" nbButton size="small" [disabled]="saving"
          (click)="cancelled.emit()">{{ 'ERP.CANCEL' | translate }}</button>
      </div>
    </form>
  `,
  styleUrls: ['../../shared/erp-add-form.scss', './erp-category-form.component.scss'],
  standalone: false,
})
export class ErpCategoryFormComponent {
  /** The chart of accounts; empty for staff who may not see it. */
  @Input() chart: any[] = [];
  /** The new category, as the API answers it. */
  @Output() saved = new EventEmitter<any>();
  @Output() cancelled = new EventEmitter<void>();

  readonly form = this.fb.group({ name: ['', [Validators.required, Validators.pattern(/\S/)]], accountId: [''] });
  saving = false;
  failure = '';

  constructor(private fb: FormBuilder, private erp: ErpService, private translate: TranslateService) { }

  /** The expense accounts that take entries. */
  get accounts(): any[] {
    return asList<any>(this.chart).filter(a => a.type === 'EXPENSE' && !a.group && a.active);
  }

  get wrong(): boolean {
    return this.form.invalid && this.form.get('name').touched;
  }

  submit() {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving) {
      return;
    }
    const { name, accountId } = this.form.value;
    this.saving = true;
    this.failure = '';
    this.erp.postQuietly('/expenses/categories', { name: name.trim(), accountId: accountId ? +accountId : null })
      .subscribe(category => {
        this.saving = false;
        this.saved.emit(category);
      }, e => {
        this.saving = false;
        this.failure = e?.error?.message || this.translate.instant('ERP.FAILED');
      });
  }
}
