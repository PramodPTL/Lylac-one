import { Component, EventEmitter, Input, Output } from '@angular/core';
import { FormBuilder, Validators } from '@angular/forms';
import { TranslateService } from '@ngx-translate/core';

import { asList } from '../../../shared/utils/as-list';
import { ErpService } from '../../services/erp.service';
import { formatUnits } from '../../shared/pack-units';
import { askOpeningItc, ITC_NEEDED, OpeningItc } from '../../shared/opening-itc';

export const ADJUSTMENT_REASONS = ['DAMAGE', 'COUNT_CORRECTION', 'EXPIRED', 'LOST', 'STOLEN', 'OTHER'];

/**
 * Corrects the stock of one batch by hand, with a reason, and shows what will be left. The API holds the
 * rules (never below zero, a manager for a large change); it also refuses a change worked out from stock
 * that has moved since, and the form then shows the new quantity.
 */
@Component({
  selector: 'ngx-erp-adjust-form',
  templateUrl: './erp-adjust-form.component.html',
  styleUrls: ['../../shared/erp-add-form.scss', './erp-adjust-form.component.scss'],
  standalone: false,
})
export class ErpAdjustFormComponent {
  /** A row of the batch list. */
  @Input() batch: any;
  /** The stock the batch holds after the change. */
  @Output() saved = new EventEmitter<number>();
  @Output() cancelled = new EventEmitter<void>();

  readonly reasons = ADJUSTMENT_REASONS;
  readonly form = this.fb.group({
    direction: ['less'],
    quantity: [null as number, [Validators.required, Validators.min(1), Validators.pattern(/^\d+$/)]],
    reason: ['', Validators.required],
    note: ['', Validators.maxLength(250)],
  });
  openingItc: OpeningItc = null;
  saving = false;
  failure = '';
  private key = '';
  private sent = '';

  constructor(private fb: FormBuilder, private erp: ErpService, private translate: TranslateService) { }

  /** Units that may be removed: not those held for online orders. */
  get free(): number {
    return this.batch.onHand - this.batch.reserved;
  }

  /** The change in units, below 0 to remove; null until a whole number is entered. */
  get change(): number | null {
    const { direction, quantity } = this.form.value;
    return this.form.get('quantity').valid ? (direction === 'less' ? -quantity : +quantity) : null;
  }

  get tooMany(): boolean {
    return this.change < -this.free;
  }

  /** What the batch will hold; null while there is nothing to show. */
  get after(): number | null {
    return this.change == null || this.tooMany ? null : this.batch.onHand + this.change;
  }

  /** A quantity of this batch's product with its unit, such as 8 STRIP + 7 TABLET (103). */
  units(quantity: number): string {
    return formatUnits(quantity, this.batch.baseUnit, this.batch.packs);
  }

  /** The quantity field sends base units; 0 or nothing counts as not entered. */
  quantityTyped(quantity: number) {
    const control = this.form.get('quantity');
    control.setValue(quantity > 0 ? quantity : null);
    control.markAsTouched();
    control.markAsDirty();
  }

  wrong(field: string): boolean {
    const control = this.form.get(field);
    return control.invalid && control.touched;
  }

  submit() {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.tooMany || this.saving) {
      return;
    }
    const change = {
      batchId: this.batch.id, quantity: this.change, reasonCode: this.form.value.reason,
      note: (this.form.value.note ?? '').trim(), expectedOnHand: this.batch.onHand,
    };
    // the same change sent again (a slow connection) carries the same key, so it counts once
    if (JSON.stringify(change) !== this.sent) {
      this.sent = JSON.stringify(change);
      this.key = `ui-${Date.now()}-${Math.random().toString(36).slice(2)}`;
    }
    this.saving = true;
    this.failure = '';
    this.erp.postQuietly('/inventory/adjustments', { ...change, idempotencyKey: this.key, openingItc: this.openingItc })
      .subscribe(movement => {
      this.saving = false;
      this.openingItc = null;
      this.saved.emit(movement.onHandAfter);
    }, e => {
      this.saving = false;
      this.failure = e?.error?.message || this.translate.instant('ERP.FAILED');
      if (e?.error?.code === 'STOCK_CHANGED' || e?.error?.code === 'INSUFFICIENT_STOCK') {
        this.reread();
      }
      // opening stock: its input tax credit is asked for, never guessed (GST fix plan E1)
      if (e?.error?.code === ITC_NEEDED && !this.openingItc) {
        this.openingItc = askOpeningItc(this.translate, this.batch.batchNo);
        if (this.openingItc) {
          this.failure = '';
          this.submit();
        }
      }
    });
  }

  private reread() {
    const { id, productId, batchNo } = this.batch;
    this.erp.getQuietly('/inventory/batches', { productId, q: batchNo }).subscribe(found => {
      this.batch = asList<any>(found).find(b => b.id === id) ?? this.batch;
    }, () => { });
  }
}
