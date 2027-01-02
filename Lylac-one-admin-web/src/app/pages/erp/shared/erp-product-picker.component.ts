import { Component, EventEmitter, Input, Output, ViewChild } from '@angular/core';

import { ErpService } from '../services/erp.service';
import { ErpComboboxComponent } from './erp-combobox.component';
import { unitLabel } from './pack-units';

/** Strength, packs, maker and SKU of a product in one line, as far as they are known. */
export const productDetails = (p: any): string => [
  p?.strength,
  (p?.packs ?? []).map((u: any) => unitLabel(u.unitCode, u.factor, p.baseUnit)).join(', '),
  p?.manufacturer,
  p?.sku,
].filter(Boolean).join(' · ');

/**
 * Chooses one of the branch's products by searching its SKU or name (ADR 0050). It replaces lists of
 * every product, which stopped at the first 100: the search asks the API for the best 20 matches.
 */
@Component({
  selector: 'ngx-erp-product-picker',
  template: `
    <ngx-erp-combobox [label]="label" [placeholder]="placeholder" [size]="size" [find]="find" [selected]="product"
      [addKey]="canAdd ? 'ERP.ADD_PRODUCT_NAMED' : null" (picked)="picked.emit($event)" (typed)="typed.emit($event)"
      (add)="add.emit($event)">
      <ng-template let-p>
        <b class="name">{{ p.name }}</b>
        <small>{{ details(p) }}</small>
      </ng-template>
    </ngx-erp-combobox>
  `,
  styles: [`
    :host { display: block; }
    .name, small { display: block; }
    small { color: var(--ly-color-text-muted); }
  `],
  standalone: false,
})
export class ErpProductPickerComponent {
  /** Already translated; the name of the field for screen readers. */
  @Input() label = '';
  @Input() placeholder = '';
  @Input() size: 'tiny' | 'small' | 'medium' = 'medium';
  @Input() product: any = null;
  /** Offers to add the typed name when no product matches. */
  @Input() canAdd = false;
  @Output() picked = new EventEmitter<any>();
  @Output() typed = new EventEmitter<string>();
  @Output() add = new EventEmitter<string>();

  @ViewChild(ErpComboboxComponent) box: ErpComboboxComponent;

  readonly details = productDetails;

  constructor(private erp: ErpService) { }

  readonly find = (q: string) => this.erp.getQuietly('/catalog/products/choices', { q });
}
