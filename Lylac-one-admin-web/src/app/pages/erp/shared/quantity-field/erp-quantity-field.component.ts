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
      <ng-container *ngIf="pack">
        <input nbInput size="small" type="number" min="0" step="1" class="n" [attr.aria-label]="pack.code"
          [disabled]="disabled" [(ngModel)]="packs" (ngModelChange)="emit()"><span class="u">{{ pack.code }}</span>
        <span class="plus">+</span>
      </ng-container>
      <input nbInput size="small" type="number" [attr.min]="allowNegative ? null : 0" step="1" class="n"
        [attr.aria-label]="label || baseUnit" [disabled]="disabled" [(ngModel)]="loose" (ngModelChange)="emit()">
      <span class="u">{{ baseUnit }}</span>
      <small class="total" *ngIf="pack">= {{ value }} {{ baseUnit }}</small>
    </span>
  `,
  styles: [`
    .qty { display: inline-flex; flex-wrap: wrap; gap: 0.3rem; align-items: center; }
    .n { width: 5rem; }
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
