import { Component, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';

type InventoryTab = 'stock' | 'batches' | 'expiry' | 'movements' | 'reservations';

/**
 * Batch inventory of the selected branch (plan V2.4 to V2.11, ADR 0029): stock per product, batches
 * with expiry, the movement ledger, reservations held for online orders, receipts and adjustments.
 */
@Component({
  selector: 'ngx-erp-inventory',
  templateUrl: './erp-inventory.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpInventoryComponent implements OnInit {
  expiry: any = null;
  expiryDays: number = null;
  expiryColumns: ErpColumn[] = [
    { key: 'productName', title: 'ERP.COL.PRODUCT' },
    { key: 'batchNo', title: 'ERP.COL.BATCH' },
    { key: 'expiryDate', title: 'ERP.COL.EXPIRY', type: 'date' },
    { key: 'daysLeft', title: 'ERP.EXPIRY.DAYS_LEFT', type: 'number' },
    { key: 'state', title: 'ERP.COL.STATUS', type: 'badge' },
    { key: 'onHand', title: 'ERP.COL.ON_HAND', type: 'number' },
    { key: 'quarantined', title: 'ERP.COL.QUARANTINED', type: 'number' },
    { key: 'value', title: 'ERP.EXPIRY.VALUE', type: 'money' },
  ];
  expiryActions: ErpRowAction[] = [{ id: 'writeoff', label: 'ERP.EXPIRY.WRITE_OFF', when: (r: any) => r.state === 'EXPIRED' }];
  tab: InventoryTab = 'stock';
  active = false;
  canAdjust = false;
  loading = false;
  query = '';
  productId: number = null;

  stock: any[] = [];
  batches: any[] = [];
  movements: any[] = [];
  reservations: any[] = [];
  products: any[] = [];

  receipt = this.emptyReceipt();
  adjusting: any = null;
  adjustment = { quantity: 0, reason: '' };

  stockColumns: ErpColumn[] = [
    { key: 'sku', title: 'ERP.COL.SKU' },
    { key: 'name', title: 'ERP.COL.PRODUCT' },
    { key: 'drugSchedule', title: 'ERP.COL.SCHEDULE' },
    { key: 'onHand', title: 'ERP.COL.ON_HAND', type: 'number' },
    { key: 'reserved', title: 'ERP.COL.RESERVED', type: 'number' },
    { key: 'quarantined', title: 'ERP.COL.QUARANTINED', type: 'number' },
    { key: 'available', title: 'ERP.COL.AVAILABLE', type: 'number' },
    { key: 'reorderLevel', title: 'ERP.COL.REORDER', type: 'number' },
    { key: 'lowStock', title: 'ERP.COL.LOW', type: 'bool' },
  ];
  stockActions: ErpRowAction[] = [{ id: 'batches', label: 'ERP.INV.SHOW_BATCHES' }];
  batchColumns: ErpColumn[] = [
    { key: 'productName', title: 'ERP.COL.PRODUCT' },
    { key: 'batchNo', title: 'ERP.COL.BATCH' },
    { key: 'expiryDate', title: 'ERP.COL.EXPIRY', type: 'date' },
    { key: 'expiryState', title: 'ERP.COL.EXPIRY_STATE', type: 'badge' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
    { key: 'mrp', title: 'ERP.COL.MRP', type: 'money' },
    { key: 'sellingPrice', title: 'ERP.COL.PRICE', type: 'money' },
    { key: 'purchaseCost', title: 'ERP.COL.COST', type: 'money' },
    { key: 'onHand', title: 'ERP.COL.ON_HAND', type: 'number' },
    { key: 'reserved', title: 'ERP.COL.RESERVED', type: 'number' },
    { key: 'available', title: 'ERP.COL.AVAILABLE', type: 'number' },
    { key: 'detailsIncomplete', title: 'ERP.COL.INCOMPLETE', type: 'bool' },
  ];
  batchActions: ErpRowAction[] = [
    { id: 'adjust', label: 'ERP.INV.ADJUST', when: () => this.canAdjust },
    { id: 'quarantine', label: 'ERP.INV.QUARANTINE', when: b => this.canAdjust && b.status === 'ACTIVE' },
    { id: 'release', label: 'ERP.INV.RELEASE', when: b => this.canAdjust && b.status === 'QUARANTINED' },
  ];
  movementColumns: ErpColumn[] = [
    { key: 'at', title: 'ERP.COL.WHEN', type: 'datetime' },
    { key: 'type', title: 'ERP.COL.TYPE', type: 'badge' },
    { key: 'batchId', title: 'ERP.COL.BATCH_ID' },
    { key: 'onHandChange', title: 'ERP.COL.ON_HAND_CHANGE', type: 'number' },
    { key: 'reservedChange', title: 'ERP.COL.RESERVED_CHANGE', type: 'number' },
    { key: 'quarantinedChange', title: 'ERP.COL.QUARANTINED_CHANGE', type: 'number' },
    { key: 'onHandAfter', title: 'ERP.COL.ON_HAND_AFTER', type: 'number' },
    { key: 'referenceType', title: 'ERP.COL.REFERENCE' },
    { key: 'referenceId', title: 'ERP.COL.ID' },
    { key: 'reason', title: 'ERP.COL.REASON' },
  ];
  reservationColumns: ErpColumn[] = [
    { key: 'orderId', title: 'ERP.COL.ORDER' },
    { key: 'productId', title: 'ERP.COL.PRODUCT_ID' },
    { key: 'batchId', title: 'ERP.COL.BATCH_ID' },
    { key: 'quantity', title: 'ERP.COL.QUANTITY', type: 'number' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
    { key: 'expiresAt', title: 'ERP.COL.EXPIRES', type: 'datetime' },
  ];

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  ngOnInit() {
    const c = this.erp.context$.value;
    this.active = !!c && c.erpInventoryActive;
    this.canAdjust = this.erp.can('inventory.adjust');
    if (this.active) {
      this.erp.get('/catalog/products').subscribe(p => this.products = p);
      this.load();
    }
  }

  show(tab: InventoryTab) {
    this.tab = tab;
    this.load();
  }

  load() {
    this.loading = true;
    const done = () => this.loading = false;
    switch (this.tab) {
      case 'stock':
        this.erp.get('/inventory/stock', this.query ? { q: this.query } : {}).subscribe(r => {
 this.stock = r; done();
}, done);
        break;
      case 'batches':
        this.erp.get('/inventory/batches', this.productId ? { productId: this.productId } : {})
          .subscribe(r => {
 this.batches = r; done();
}, done);
        break;
      case 'expiry':
        this.erp.get('/inventory/expiry', this.expiryDays ? { days: this.expiryDays } : {})
          .subscribe(r => {
 this.expiry = r; done();
}, done);
        break;
      case 'movements':
        this.erp.get('/inventory/movements', this.productId ? { productId: this.productId } : {})
          .subscribe(r => {
 this.movements = r; done();
}, done);
        break;
      case 'reservations':
        this.erp.get('/inventory/reservations').subscribe(r => {
 this.reservations = r; done();
}, done);
        break;
    }
  }

  writeOffExpired(e: { action: string; row: any }) {
    if (!window.confirm(this.translate.instant('ERP.EXPIRY.CONFIRM', { batch: e.row.batchNo }))) {
      return;
    }
    this.erp.post('/inventory/expiry/write-off', { batchId: e.row.batchId, reason: 'Expired' }).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.EXPIRY.WRITTEN_OFF'));
      this.load();
    }, x => this.error(x));
  }

  switchOn() {
    this.erp.post('/inventory/activation', {}).subscribe((r: any) => {
      this.toastr.success(this.translate.instant('ERP.INV.SWITCHED_ON', { batches: r.batches, units: r.units }));
      this.erp.loadContext().subscribe(() => this.ngOnInit());
    }, e => this.error(e));
  }

  onStockAction(e: { action: string; row: any }) {
    if (e.action === 'batches') {
      this.productId = e.row.productId;
      this.show('batches');
    }
  }

  onBatchAction(e: { action: string; row: any }) {
    if (e.action === 'adjust') {
      this.adjusting = e.row;
      this.adjustment = { quantity: 0, reason: '' };
      return;
    }
    const status = e.action === 'quarantine' ? 'QUARANTINED' : 'ACTIVE';
    this.erp.put(`/inventory/batches/${e.row.id}/status/${status}`, {}).subscribe(() => this.load(), x => this.error(x));
  }

  saveAdjustment() {
    this.erp.post('/inventory/adjustments', { batchId: this.adjusting.id, ...this.adjustment }).subscribe(() => {
      this.adjusting = null;
      this.toastr.success(this.translate.instant('ERP.SAVED'));
      this.load();
    }, e => this.error(e));
  }

  receive() {
    this.erp.post('/inventory/receipts', this.receipt).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.INV.RECEIVED'));
      this.receipt = this.emptyReceipt();
      this.load();
    }, e => this.error(e));
  }

  clearProduct() {
    this.productId = null;
    this.load();
  }

  private emptyReceipt() {
    return { productId: null, batchNo: '', mfgDate: null, expiryDate: null, quantity: 1, purchaseCost: 0,
      sellingPrice: 0, mrp: 0, unit: null };
  }

  private error(e: any) {
    this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED'));
  }
}
