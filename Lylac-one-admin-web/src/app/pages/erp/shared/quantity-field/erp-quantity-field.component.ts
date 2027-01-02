import { Component, EventEmitter, Input, OnChanges, Output } from '@angular/core';

import { ApiPack, packsOf, PackUnit, usualPack } from '../pack-units';

/**
 * A quantity typed as packs and loose units together, such as 8 STRIP + 7 TABLET, and sent as base units
 * (103), so the APIs behind it do not change (units plan, phase 3). With no pack it is one box of base units.
 */
@Component({
  selector: 'ngx-erp-quantity-field',
  template: `
    <span class="qty">
      <span class="boxes">
        <span class="part" *ngIf="pack">
          <input nbInput size="small" type="number" min="0" step="1" class="n" [attr.aria-label]="pack.code"
            [disabled]="disabled" [(ngModel)]="packs" (ngModelChange)="emit()"><span class="u">{{ pack.code }}</span>
        </span>
        <span class="part">
          <span class="plus" *ngIf="pack">+</span>
          <input nbInput size="small" type="number" [attr.min]="allowNegative ? null : 0" step="1" class="n"
            [attr.aria-label]="label || baseUnit" [disabled]="disabled" [(ngModel)]="loose" (ngModelChange)="emit()">
          <span class="u">{{ baseUnit }}</span>
        </span>
      </span>
      <small class="total" *ngIf="pack">= {{ value }} {{ baseUnit }}</small>
    </span>
  `,
  styles: [`
    /* A box wraps together with its unit and the total has its own line; apart, "5 TABLET" and "= 105 TABLET"
       read as "TABLET = 105 TABLET" in a narrow column. */
    .qty { display: inline-flex; flex-direction: column; gap: 0.3rem; align-items: flex-start; }
    .boxes { display: flex; flex-wrap: wrap; gap: 0.3rem; align-items: center; }
    .part { display: inline-flex; gap: 0.3rem; align-items: center; }
    .n { width: 5rem; }
    .u, .total { white-space: nowrap; }
    .u, .plus, .total { color: var(--ly-color-text-muted); font-size: 0.8rem; }
  `],
  standalone: false,
})
export class ErpQuantityFieldComponent implements OnChanges {
  @Input() baseUnit = '';
  @Input() unitPacks: ApiPack[] = [];
  /** The quantity in base units. */
  @Input() value = 0;
  @Input() disabled = false;
  @Input() allowNegative = false;
  /** Already translated; for screen readers when the base unit alone does not say what is asked. */
  @Input() label = '';
  @Output() valueChange = new EventEmitter<number>();

  pack: PackUnit | undefined;
  packs = 0;
  loose = 0;

  ngOnChanges() {
    this.pack = usualPack(packsOf(this.unitPacks));
    const v = +this.value || 0;
    if (v !== this.total()) {
      const n = Math.abs(v);
      this.packs = this.pack && v >= 0 ? Math.floor(n / this.pack.factor) : 0;
      this.loose = this.pack && v >= 0 ? n % this.pack.factor : v;
    }
  }

  /** Packs times their size plus the loose units. */
  total(): number {
    return (this.pack ? (+this.packs || 0) * this.pack.factor : 0) + (+this.loose || 0);
  }

  emit() {
    this.value = this.total();
    this.valueChange.emit(this.value);
  }
}
