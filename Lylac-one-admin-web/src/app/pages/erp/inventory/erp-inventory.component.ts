import { Component, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { Subscription } from 'rxjs';
import { map } from 'rxjs/operators';

import { ErpService } from '../services/erp.service';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';
import { formatUnits, PackUnit, pageWithUnits, unitLabel, usualPack, withPrices, withUnits } from '../shared/pack-units';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { FilterDate, FilterSelect } from '../../shared/ui/filter-bar/filter-bar.component';
import { AddressList } from '../../shared/utils/address-list';
import { asList } from '../../shared/utils/as-list';
import { PagedList } from '../../shared/utils/paged-list';
import { languageOf, Memo } from '../../shared/utils/memo';
import { ErpAdjustFormComponent } from './adjust-form/erp-adjust-form.component';
import { ErpQuarantineFormComponent } from './quarantine-form/erp-quarantine-form.component';
import { askOpeningItc, ITC_NEEDED } from '../shared/opening-itc';

type InventoryTab = 'stock' | 'batches' | 'expiry' | 'movements' | 'reservations' | 'transfers';

const TABS: InventoryTab[] = ['stock', 'batches', 'expiry', 'movements', 'reservations', 'transfers'];

/** The batch prices that switch between per base unit and per usual pack. */
const BATCH_PRICES = ['mrp', 'sellingPrice', 'purchaseCost'];

/**
 * Batch inventory of the selected branch (plan V2.4 to V2.11, ADR 0029): stock per product, batches
 * with expiry, the movement ledger, reservations held for online orders, receipts and adjustments. The tab
 * is in the address, and so is the place in the expiry list (ADR 0052).
 */
@Component({
  selector: 'ngx-erp-inventory',
  templateUrl: './erp-inventory.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpInventoryComponent implements OnInit, OnDestroy {
  @ViewChild(ErpAdjustFormComponent) adjustForm: ErpAdjustFormComponent;
  @ViewChild(ErpQuarantineFormComponent) quarantineForm: ErpQuarantineFormComponent;

  /** Totals of expired and soon expiring stock. */
  expiry: any = null;
  /** For the expiry list's supplier filter; empty for staff who may not see suppliers. */
  suppliers: any[] = [];
  expiryColumns: ErpColumn[] = [
    { key: 'productName', title: 'ERP.COL.PRODUCT', sort: 'product' },
    { key: 'batchNo', title: 'ERP.COL.BATCH' },
    { key: 'expiryDate', title: 'ERP.COL.EXPIRY', type: 'date', sort: 'expiry' },
    { key: 'daysLeft', title: 'ERP.EXPIRY.DAYS_LEFT', type: 'number' },
    { key: 'state', title: 'ERP.COL.STATUS', type: 'badge' },
    { key: 'unitsUnits', title: 'ERP.COL.QUANTITY', sort: 'quantity' },
    { key: 'quarantinedUnits', title: 'ERP.COL.QUARANTINED' },
    { key: 'value', title: 'ERP.EXPIRY.VALUE', type: 'money', sort: 'value' },
  ];
  expiryActions: ErpRowAction[] = [{ id: 'writeoff', label: 'ERP.EXPIRY.WRITE_OFF', when: (r: any) => r.state === 'EXPIRED' }];
  tab: InventoryTab = 'stock';
  active = false;
  canAdjust = false;
  /** May set a batch aside and put it back on sale. */
  canApprove = false;
  productId: number = null;

  /** Lists paged, sorted and filtered by the API (ADR 0050). */
  /** Every quantity is shown with its unit, as packs and loose units (units plan, phase 3). */
  readonly stockList = new PagedList(p => this.erp.getPage('/inventory/stock', p).pipe(
    map(pageWithUnits(['onHand', 'reserved', 'quarantined', 'available', 'reorderLevel']))),
    { size: 50, storageKey: 'erp.inventory.stock' });
  readonly batchList = new PagedList(p => this.erp.getPage('/inventory/batches', p).pipe(
    map(pageWithUnits(['onHand', 'reserved', 'available'])),
    map(page => ({ ...page, items: page.items.map(r => withPrices(r, BATCH_PRICES, this.batchPricesPerPack)) }))),
    { size: 50 });
  readonly movementList = new PagedList(p => this.erp.getPage('/inventory/movements', p).pipe(
    map(pageWithUnits(['onHandChange', 'reservedChange', 'quarantinedChange', 'onHandAfter']))), { size: 50 });
  readonly reservationList = new PagedList(p => this.erp.getPage('/inventory/reservations', p).pipe(
    map(pageWithUnits(['quantity']))), { size: 50, filters: { status: 'ACTIVE' } });
  readonly expiryList = new AddressList(p => this.erp.getPage('/inventory/expiry/batches', p).pipe(
    // what the batch holds in all, as its value is worked out
    map(page => ({
      ...page,
      items: page.items.map(r => withUnits({ ...r, units: r.onHand + r.quarantined }, ['units', 'quarantined'])),
    }))),
    this.router, this.route, {
      sort: 'expiry', direction: 'asc', sorts: ['expiry', 'product', 'quantity', 'value'],
      filters: ['q', 'status', 'supplierId', 'from', 'to'],
    });
  /** The product chosen to receive stock, as the picker shows it. */
  receiptProduct: any = null;
  /** Its base unit and packs; the quantity and the three prices are for one of the chosen unit. */
  receiptUnits: PackUnit[] = [];
  readonly unitLabel = unitLabel;

  receipt = this.emptyReceipt();
  /** The batch whose stock is being corrected, and the one being set aside. */
  adjusting: any = null;
  quarantining: any = null;

  stockColumns: ErpColumn[] = [
    { key: 'sku', title: 'ERP.COL.SKU', sort: 'sku' },
    { key: 'name', title: 'ERP.COL.PRODUCT', sort: 'name' },
    { key: 'drugSchedule', title: 'ERP.COL.SCHEDULE' },
    { key: 'onHandUnits', title: 'ERP.COL.ON_HAND' },
    { key: 'reservedUnits', title: 'ERP.COL.RESERVED' },
    { key: 'quarantinedUnits', title: 'ERP.COL.QUARANTINED' },
    { key: 'availableUnits', title: 'ERP.COL.AVAILABLE' },
    { key: 'reorderLevelUnits', title: 'ERP.COL.REORDER' },
    { key: 'lowStock', title: 'ERP.COL.LOW', type: 'bool', yesTone: 'pending' },
  ];
  stockActions: ErpRowAction[] = [{ id: 'batches', label: 'ERP.INV.SHOW_BATCHES' }];
  /** Batch prices per base unit, or per usual pack when this is on. */
  batchPricesPerPack = false;
  batchColumns: ErpColumn[] = [
    { key: 'productName', title: 'ERP.COL.PRODUCT', sort: 'product' },
    { key: 'batchNo', title: 'ERP.COL.BATCH', sort: 'batch' },
    { key: 'expiryDate', title: 'ERP.COL.EXPIRY', type: 'date', sort: 'expiry' },
    { key: 'expiryState', title: 'ERP.COL.EXPIRY_STATE', type: 'badge' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
    { key: 'priceUnit', title: 'ERP.INV.PRICES_PER' },
    { key: 'mrpShown', title: 'ERP.COL.MRP', type: 'money' },
    { key: 'sellingPriceShown', title: 'ERP.COL.PRICE', type: 'money' },
    { key: 'purchaseCostShown', title: 'ERP.COL.COST', type: 'money' },
    { key: 'onHandUnits', title: 'ERP.COL.ON_HAND' },
    { key: 'reservedUnits', title: 'ERP.COL.RESERVED' },
    { key: 'availableUnits', title: 'ERP.COL.AVAILABLE' },
    { key: 'detailsIncomplete', title: 'ERP.COL.INCOMPLETE', type: 'bool' },
  ];
  batchActions: ErpRowAction[] = [
    { id: 'adjust', label: 'ERP.INV.ADJUST', when: () => this.canAdjust },
    { id: 'quarantine', label: 'ERP.INV.QUARANTINE', when: b => this.canApprove && b.status === 'ACTIVE' },
    { id: 'release', label: 'ERP.INV.RELEASE', when: b => this.canApprove && b.status === 'QUARANTINED' },
    { id: 'transfer', label: 'ERP.TR.SEND',
      when: b => this.canAdjust && b.onHand > 0 && this.otherBranches.length > 0 },
  ];
  // GST fix plan phase 9: stock moved between branches, on a challan within one GSTIN or a tax invoice between two
  transfers: any[] = [];
  sending: any = null;
  transfer = { toBranchId: null as number, quantity: 1, note: '' };
  transferColumns: ErpColumn[] = [
    { key: 'number', title: 'ERP.COL.NUMBER' },
    { key: 'kind', title: 'ERP.TR.KIND', type: 'badge' },
    { key: 'fromName', title: 'ERP.TR.FROM' },
    { key: 'toName', title: 'ERP.TR.TO' },
    { key: 'transferDate', title: 'ERP.COL.DATE', type: 'date' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
    { key: 'taxableTotal', title: 'ERP.TR.VALUE', type: 'money' },
    { key: 'igst', title: 'IGST', type: 'money' },
  ];
  transferActions: ErpRowAction[] = [
    { id: 'receive', label: 'ERP.TR.RECEIVE', when: t => this.canAdjust && t.status === 'SENT'
      && t.toBranchId === this.erp.context$.value?.branchId },
  ];
  movementColumns: ErpColumn[] = [
    { key: 'at', title: 'ERP.COL.WHEN', type: 'datetime' },
    { key: 'type', title: 'ERP.COL.TYPE', type: 'badge' },
    { key: 'batchId', title: 'ERP.COL.BATCH_ID' },
    { key: 'onHandChangeUnits', title: 'ERP.COL.ON_HAND_CHANGE' },
    { key: 'reservedChangeUnits', title: 'ERP.COL.RESERVED_CHANGE' },
    { key: 'quarantinedChangeUnits', title: 'ERP.COL.QUARANTINED_CHANGE' },
    { key: 'onHandAfterUnits', title: 'ERP.COL.ON_HAND_AFTER' },
    { key: 'referenceType', title: 'ERP.COL.REFERENCE' },
    { key: 'referenceId', title: 'ERP.COL.ID' },
    { key: 'reason', title: 'ERP.COL.REASON' },
  ];
  reservationColumns: ErpColumn[] = [
    { key: 'orderId', title: 'ERP.COL.ORDER' },
    { key: 'productId', title: 'ERP.COL.PRODUCT_ID' },
    { key: 'batchId', title: 'ERP.COL.BATCH_ID' },
    { key: 'quantityUnits', title: 'ERP.COL.QUANTITY' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
    { key: 'expiresAt', title: 'ERP.COL.EXPIRES', type: 'datetime', sort: 'expires' },
  ];

  readonly movementTypes = ['OPENING', 'RECEIPT', 'ISSUE', 'ADJUSTMENT', 'TRANSFER_OUT', 'TRANSFER_IN', 'RESERVE',
    'RELEASE', 'SALE', 'PURCHASE_RETURN', 'CUSTOMER_RETURN', 'RESTOCK', 'EXPIRY_WRITE_OFF', 'WRITE_OFF'];

  private readonly memo = new Memo();
  private address: Subscription;

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService,
              private router: Router, private route: ActivatedRoute, private confirm: ConfirmService) { }

  /** The business's other branches, where stock can be sent. */
  get otherBranches(): any[] {
    const ctx = this.erp.context$.value;
    return (ctx?.branches ?? []).filter(b => b.id !== ctx.branchId && b.active !== false);
  }

  get expirySelects(): FilterSelect[] {
    return this.memo.get('expirySelects', [...languageOf(this.translate), this.suppliers], () => [{
      key: 'status', label: this.translate.instant('ERP.INV.EXPIRING'),
      all: this.translate.instant('ERP.INV.ANY_EXPIRY'),
      options: [{ value: 'EXPIRED', label: this.translate.instant('ERP.EXPIRY.EXPIRED') }, ...['30', '60', '90']
        .map(v => ({ value: v, label: this.translate.instant('ERP.INV.WITHIN_DAYS', { days: v }) }))],
    }, ...(this.suppliers.length ? [{
      key: 'supplierId', label: this.translate.instant('ERP.COL.SUPPLIER'),
      all: this.translate.instant('ERP.EXPIRY.ALL_SUPPLIERS'),
      options: this.suppliers.map(s => ({ value: String(s.id), label: s.name })),
    }] : [])]);
  }

  get expiryDates(): FilterDate[] {
    return this.memo.get('expiryDates', [...languageOf(this.translate)], () => [
      { key: 'from', label: this.translate.instant('ERP.EXPIRY.FROM') },
      { key: 'to', label: this.translate.instant('ERP.EXPIRY.TO') },
    ]);
  }

  /** Filters of the batch list (the backend's batch statuses) and of the movement list. */
  get batchSelects(): FilterSelect[] {
    return this.memo.get('batchSelects', [...languageOf(this.translate)], () => [{
      key: 'status', label: this.translate.instant('ERP.COL.STATUS'), all: this.translate.instant('ERP.ALL_STATUSES'),
      options: ['ACTIVE', 'QUARANTINED', 'RECALLED', 'WRITTEN_OFF'].map(v => ({ value: v, label: v })),
    }, {
      key: 'expiringInDays', label: this.translate.instant('ERP.INV.EXPIRING'),
      all: this.translate.instant('ERP.INV.ANY_EXPIRY'),
      options: ['30', '90', '180']
        .map(v => ({ value: v, label: this.translate.instant('ERP.INV.WITHIN_DAYS', { days: v }) })),
    }]);
  }

  get movementSelects(): FilterSelect[] {
    return this.memo.get('movementSelects', [...languageOf(this.translate)], () => [{
      key: 'type', label: this.translate.instant('ERP.COL.TYPE'), all: this.translate.instant('ERP.ALL_TYPES'),
      options: this.movementTypes.map(v => ({ value: v, label: v })),
    }]);
  }

  get reservationSelects(): FilterSelect[] {
    return this.memo.get('reservationSelects', [...languageOf(this.translate)], () => [{
      key: 'status', label: this.translate.instant('ERP.COL.STATUS'), all: this.translate.instant('ERP.ALL_STATUSES'),
      options: ['ACTIVE', 'CONSUMED', 'RELEASED'].map(v => ({ value: v, label: v })),
    }]);
  }

  /** How many base units one of the chosen unit holds, shown beside it. */
  get receiptFactor(): number {
    return this.receiptUnits.find(u => u.code === this.receipt.unit)?.factor ?? 1;
  }

  ngOnInit() {
    const c = this.erp.context$.value;
    this.active = !!c && c.erpInventoryActive;
    this.canAdjust = this.erp.can('inventory.adjust');
    this.canApprove = this.erp.can('inventory.approve');
    if (this.active && !this.address) {
      this.address = this.route.queryParamMap.subscribe(params => {
        const earlier = this.tab;
        this.tab = TABS.find(t => t === params.get('tab')) ?? 'stock';
        if (this.tab === 'expiry') {
          this.expiryList.read(params);
          if (earlier !== 'expiry') {
            this.loadExpiryFigures();
          }
        } else {
          this.load();
        }
      });
    }
  }

  ngOnDestroy() {
    this.address?.unsubscribe();
    [this.stockList, this.batchList, this.movementList, this.reservationList, this.expiryList].forEach(l => l.close());
  }

  /** The address holds the tab: another one opens when the address has changed, this one is read again. */
  show(tab: InventoryTab) {
    if (tab === this.tab) {
      this.load();
    } else {
      this.router.navigate([], { relativeTo: this.route, queryParams: { tab: tab === 'stock' ? null : tab } });
    }
  }

  load() {
    switch (this.tab) {
      case 'stock':
        this.stockList.load();
        break;
      case 'batches':
        this.batchList.filters = { ...this.batchList.filters, productId: this.productId ? String(this.productId) : '' };
        this.batchList.load();
        break;
      case 'expiry':
        this.expiryList.load();
        this.loadExpiryFigures();
        break;
      case 'movements':
        this.movementList.filters = {
          ...this.movementList.filters, productId: this.productId ? String(this.productId) : '',
        };
        this.movementList.load();
        break;
      case 'reservations':
        this.reservationList.load();
        break;
      case 'transfers':
        this.loadTransfers();
        break;
    }
  }

  loadTransfers() {
    const name = (id: number) => (this.erp.context$.value?.branches ?? []).find(b => b.id === id)?.name ?? String(id);
    this.erp.get('/inventory/transfers').subscribe((list: any[]) =>
      this.transfers = (list ?? []).map(t => ({ ...t, fromName: name(t.fromBranchId), toName: name(t.toBranchId) })));
  }

  /** Sends units of one batch to another branch (GST fix plan R4). */
  sendTransfer() {
    const body = { toBranchId: +this.transfer.toBranchId, note: this.transfer.note,
      lines: [{ batchId: this.sending.id, quantity: +this.transfer.quantity }] };
    this.erp.post('/inventory/transfers', body).subscribe((t: any) => {
      const done = t.kind === 'TAX_INVOICE' ? 'ERP.TR.SENT_INVOICE' : 'ERP.TR.SENT_CHALLAN';
      this.toastr.success(this.translate.instant(done, { number: t.number }));
      this.sending = null;
      this.load();
    }, e => this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED')));
  }

  onTransferAction(e: { action: string; row: any }) {
    if (e.action === 'receive') {
      this.erp.post(`/inventory/transfers/${e.row.id}/receive`, {}).subscribe(() => {
        this.toastr.success(this.translate.instant('ERP.TR.RECEIVED'));
        this.loadTransfers();
      }, err => this.toastr.error(err?.error?.message || this.translate.instant('ERP.FAILED')));
    }
  }

  writeOffExpired(e: { action: string; row: any }) {
    if (!window.confirm(this.translate.instant('ERP.EXPIRY.CONFIRM', { batch: e.row.batchNo }))) {
      return;
    }
    this.writeOff({ batchId: e.row.batchId, reason: 'Expired' }, e.row.batchNo);
  }

  /** Opening stock has no purchase bill: its input tax credit is asked for when the server needs it (E1). */
  writeOff(body: any, batchNo: string) {
    this.erp.postQuietly('/inventory/expiry/write-off', body).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.EXPIRY.WRITTEN_OFF'));
      this.load();
    }, x => {
      const itc = x?.error?.code === ITC_NEEDED && !body.openingItc ? askOpeningItc(this.translate, batchNo) : null;
      if (itc) {
        this.writeOff({ ...body, openingItc: itc }, batchNo);
      } else {
        this.error(x);
      }
    });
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
    } else if (e.action === 'quarantine') {
      this.quarantining = e.row;
    } else if (e.action === 'transfer') {
      this.sending = e.row;
      this.transfer = { toBranchId: this.otherBranches[0]?.id ?? null, quantity: 1, note: '' };
    } else {
      this.release(e.row);
    }
  }

  adjusted(onHand: number) {
    const units = formatUnits(onHand, this.adjusting?.baseUnit, this.adjusting?.packs);
    this.adjusting = null;
    this.toastr.success(this.translate.instant('ERP.INV.ADJUSTED', { count: units }));
    this.load();
  }

  quarantined() {
    this.toastr.success(this.translate.instant('ERP.INV.QUARANTINE_DONE', { batch: this.quarantining.batchNo }));
    this.quarantining = null;
    this.load();
  }

  /** Stock usually comes in strips: the form starts on the usual pack, and the backend converts it to base units. */
  pickReceiptProduct(product: any) {
    this.receiptProduct = product;
    this.receipt.productId = product.productId;
    const base: PackUnit = { code: product.baseUnit || 'UNIT', factor: 1 };
    const packs: PackUnit[] = asList<any>(product.packs).filter(u => u.factor > 1)
      .map(u => ({ code: u.unitCode, factor: u.factor }));
    this.receiptUnits = [base, ...packs];
    this.receipt.unit = (usualPack(packs) || base).code;
  }

  receive() {
    this.erp.post('/inventory/receipts', this.receipt).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.INV.RECEIVED'));
      this.receipt = this.emptyReceipt();
      this.receiptProduct = null;
      this.receiptUnits = [];
      this.load();
    }, e => this.error(e));
  }

  /** Shows batch prices per usual pack, or back per base unit; the page is read again with the new prices. */
  toggleBatchPrices() {
    this.batchPricesPerPack = !this.batchPricesPerPack;
    this.batchList.load();
  }

  clearProduct() {
    this.productId = null;
    this.load();
  }

  private release(batch: any) {
    this.confirm.ask({
      heading: 'ERP.INV.RELEASE_ASK', text: 'ERP.INV.RELEASE_TEXT', confirm: 'ERP.INV.RELEASE', cancel: 'ERP.CANCEL',
      params: { batch: batch.batchNo },
    }).subscribe(yes => {
      if (yes) {
        this.erp.put(`/inventory/batches/${batch.id}/status/ACTIVE`, {}).subscribe(() => {
          this.toastr.success(this.translate.instant('ERP.INV.RELEASE_DONE', { batch: batch.batchNo }));
          this.load();
        }, x => this.error(x));
      }
    });
  }

  /** Read when the tab opens and after a write-off, not for every page; the list shows its own failure. */
  private loadExpiryFigures() {
    this.erp.getQuietly('/inventory/expiry/summary').subscribe(r => this.expiry = r, () => this.expiry = null);
    if (!this.suppliers.length && this.erp.can('purchasing.view')) {
      this.erp.getQuietly('/purchasing/suppliers').subscribe(all => this.suppliers = asList(all), () => { });
    }
  }

  private emptyReceipt() {
    return { productId: null, batchNo: '', mfgDate: null, expiryDate: null, quantity: 1, purchaseCost: 0,
      sellingPrice: 0, mrp: 0, unit: null };
  }

  private error(e: any) {
    this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED'));
  }
}
