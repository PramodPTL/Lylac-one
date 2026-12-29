import { Component, EventEmitter, Input, OnChanges, OnDestroy, Output, SimpleChanges } from '@angular/core';
import { Observable, of, Subscription } from 'rxjs';
import { tap } from 'rxjs/operators';

import { asList } from '../../../shared/utils/as-list';
import { ErpService } from '../../services/erp.service';

const plain = (batchNo: string) => (batchNo ?? '').trim().toUpperCase();

/**
 * The batch number of a bill line. While it is typed, the earlier batches of the line's product in this
 * branch are offered; a new number may be typed all the same. `known` tells the bill which existing batch
 * has exactly this number: `undefined` while that is being looked up, `null` when there is none.
 */
@Component({
  selector: 'ngx-erp-batch-field',
  template: `
    <ngx-erp-combobox [free]="true" [minLetters]="0" [label]="'ERP.COL.BATCH' | translate" [find]="find"
      [value]="batchNo" [textOf]="numberOf" (typed)="type($event)" (picked)="pick($event)">
      <ng-template let-b>
        <b class="number">{{ b.batchNo }}</b>
        <small>{{ 'ERP.COL.EXPIRY' | translate }} {{ (b.expiryDate | date:'MM/yyyy') || '–' }} ·
          {{ 'ERP.COL.MRP' | translate }} ₹{{ b.mrp * factor | number:'1.2-2' }} ·
          {{ b.onHand }} {{ 'ERP.PUR.IN_STOCK' | translate }}</small>
        <ngx-status-badge *ngIf="b.status !== 'ACTIVE'" tone="pending" [label]="b.status"></ngx-status-badge>
        <ngx-status-badge *ngIf="b.expiryState === 'EXPIRED'" tone="danger"
          [label]="'ERP.EXPIRY.EXPIRED' | translate"></ngx-status-badge>
      </ng-template>
    </ngx-erp-combobox>
  `,
  styles: [`
    :host { display: block; }
    .number, small { display: block; }
    small { color: var(--ly-color-text-muted); }
  `],
  standalone: false,
})
export class ErpBatchFieldComponent implements OnChanges, OnDestroy {
  @Input() productId: number = null;
  @Input() batchNo = '';
  /** Base units in the unit of the line: a batch keeps its MRP per base unit. */
  @Input() factor = 1;
  @Output() batchNoChange = new EventEmitter<string>();
  @Output() picked = new EventEmitter<any>();
  @Output() known = new EventEmitter<any>();

  private lookup: Subscription;

  constructor(private erp: ErpService) { }

  readonly numberOf = (b: any) => b.batchNo;
  readonly find = (q: string): Observable<any[]> => {
    const productId = this.productId;
    if (!productId) {
      return of([]);
    }
    return this.erp.getQuietly('/inventory/batches/suggestions', { productId, q }).pipe(
      tap(found => this.compare(productId, q, asList(found)), () => this.compare(productId, q, [])));
  };

  /** Another product has other batches: what is typed already is looked up among them. */
  ngOnChanges(changes: SimpleChanges) {
    if (changes.productId && !changes.productId.firstChange && plain(this.batchNo)) {
      this.lookup?.unsubscribe();
      this.lookup = this.find(this.batchNo.trim()).subscribe({ error: () => { } });
    }
  }

  ngOnDestroy() {
    this.lookup?.unsubscribe();
  }

  type(text: string) {
    this.batchNo = text;
    this.batchNoChange.emit(text);
    this.known.emit(this.productId && plain(text) ? undefined : null);
  }

  pick(batch: any) {
    this.batchNo = batch.batchNo;
    this.batchNoChange.emit(batch.batchNo);
    this.known.emit(batch);
    this.picked.emit(batch);
  }

  private compare(productId: number, q: string, found: any[]) {
    if (productId === this.productId && plain(q) === plain(this.batchNo)) {
      this.known.emit(plain(q) ? found.find(b => plain(b.batchNo) === plain(q)) ?? null : null);
    }
  }
}
