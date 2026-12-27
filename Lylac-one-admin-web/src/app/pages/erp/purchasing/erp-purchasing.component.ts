import { Component, OnDestroy, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';
import { PackUnit, usualPack } from '../shared/pack-units';
import { asList } from '../../shared/utils/as-list';
import { FilterSelect } from '../../shared/ui/filter-bar/filter-bar.component';
import { PagedList } from '../../shared/utils/paged-list';
import { languageOf, Memo } from '../../shared/utils/memo';
import { map } from 'rxjs/operators';

type PurchasingTab = 'bills' | 'entry' | 'suppliers' | 'returns' | 'expiry';

/**
 * Purchasing (plan V5.1, V5.2, V5.4 to V5.6): suppliers with balances, bill entry laid out like a
 * paper bill (Enter moves across, a new line appears at the end), receiving, and returns.
 */
@Component({
  selector: 'ngx-erp-purchasing',
  templateUrl: './erp-purchasing.component.html',
  styleUrls: ['../erp-page.scss', './erp-purchasing.component.scss'],
  standalone: false,
})
export class ErpPurchasingComponent implements OnInit, OnDestroy {
  tab: PurchasingTab = 'bills';
  loading = false;
  canManage = false;
  suppliers: any[] = [];
  products: any[] = [];
  /** Lists paged, sorted and filtered by the API, kept where they were left in this tab of the browser (ADR 0050). */
  readonly billList = new PagedList(p => this.erp.getPage('/purchasing/invoices', p),
    { size: 50, storageKey: 'erp.purchasing.bills' });
  readonly supplierList = new PagedList(p => this.erp.getPage('/purchasing/suppliers', p),
    { size: 50, sort: 'name', direction: 'asc', storageKey: 'erp.purchasing.suppliers' });
  readonly returnList = new PagedList(p => this.erp.getPage('/purchasing/returns', p),
    { size: 50, storageKey: 'erp.purchasing.returns' });
  readonly expiryList = new PagedList(p => this.erp.getPage('/purchasing/expiry-returns', p).pipe(
    map(page => ({
      ...page,
      items: page.items.map(x => ({ ...x, supplierName: this.suppliers.find(s => s.id === x.supplierId)?.name })),
    }))),
  { size: 50, storageKey: 'erp.purchasing.expiry' });
  bill: any = null;
  statement: any = null;
  entry = this.emptyBill();
  supplier = this.emptySupplier();
  returning: { [lineId: number]: number } = {};
  returnReason = '';
  expired: any[] = [];
  expirySupplier: number = null;
  expirySend: { [batchId: number]: number } = {};
  crediting: any = null;
  credit = { creditNoteNo: '', taxable: null, tax: 0 };
  expiryColumns: ErpColumn[] = [
    { key: 'returnDate', title: 'ERP.COL.DATE', type: 'date' },
    { key: 'number', title: 'ERP.COL.NUMBER' },
    { key: 'supplierName', title: 'ERP.COL.SUPPLIER' },
    { key: 'costValue', title: 'ERP.EXPIRY.VALUE', type: 'money' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
    { key: 'creditNoteNo', title: 'ERP.COL.CREDIT_NOTE' },
  ];
  expiryActions: ErpRowAction[] = [{ id: 'credit', label: 'ERP.XR.RECORD_CREDIT', when: (r: any) => r.status === 'SENT' },
    { id: 'reject', label: 'ERP.XR.REJECTED', when: (r: any) => r.status === 'SENT' }];

  billColumns: ErpColumn[] = [
    { key: 'invoiceDate', title: 'ERP.COL.DATE', type: 'date', sort: 'date' },
    { key: 'supplierName', title: 'ERP.COL.SUPPLIER' },
    { key: 'supplierInvoiceNo', title: 'ERP.COL.BILL_NO' },
    { key: 'number', title: 'ERP.COL.NUMBER', sort: 'number' },
    { key: 'grandTotal', title: 'ERP.COL.AMOUNT', type: 'money', sort: 'total' },
    { key: 'dueDate', title: 'ERP.COL.DUE', type: 'date', sort: 'due' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
  ];
  billActions: ErpRowAction[] = [{ id: 'open', label: 'ERP.OPEN' }];
  lineColumns: ErpColumn[] = [
    { key: 'productName', title: 'ERP.COL.PRODUCT' },
    { key: 'batchNo', title: 'ERP.COL.BATCH' },
    { key: 'expiryDate', title: 'ERP.COL.EXPIRY', type: 'date' },
    { key: 'quantity', title: 'ERP.COL.QUANTITY', type: 'number' },
    { key: 'freeQuantity', title: 'ERP.COL.FREE', type: 'number' },
    { key: 'rate', title: 'ERP.COL.RATE', type: 'money' },
    { key: 'discountPercent', title: 'ERP.COL.DISC', type: 'number' },
    { key: 'tax.taxableValue', title: 'ERP.GST.TAXABLE', type: 'money' },
    { key: 'tax.total', title: 'ERP.COL.AMOUNT', type: 'money' },
    { key: 'unitCost', title: 'ERP.COL.UNIT_COST', type: 'money' },
    { key: 'returnedQuantity', title: 'ERP.COL.RETURNED', type: 'number' },
  ];
  supplierColumns: ErpColumn[] = [
    { key: 'name', title: 'ERP.COL.NAME', sort: 'name' },
    { key: 'gstin', title: 'ERP.F.GSTIN' },
    { key: 'stateCode', title: 'ERP.COL.STATE' },
    { key: 'phone', title: 'ERP.COL.PHONE' },
    { key: 'paymentTermsDays', title: 'ERP.COL.TERMS', type: 'number' },
    { key: 'balance', title: 'ERP.COL.OWED', type: 'money' },
  ];
  supplierActions: ErpRowAction[] = [{ id: 'statement', label: 'ERP.PUR.STATEMENT' }];
  statementColumns: ErpColumn[] = [
    { key: 'date', title: 'ERP.COL.DATE', type: 'date' },
    { key: 'number', title: 'ERP.COL.NUMBER' },
    { key: 'narration', title: 'ERP.COL.NARRATION' },
    { key: 'debit', title: 'ERP.COL.DEBIT', type: 'money' },
    { key: 'credit', title: 'ERP.COL.CREDIT', type: 'money' },
    { key: 'balance', title: 'ERP.COL.BALANCE', type: 'money' },
  ];
  returnColumns: ErpColumn[] = [
    { key: 'returnDate', title: 'ERP.COL.DATE', type: 'date', sort: 'date' },
    { key: 'number', title: 'ERP.COL.NUMBER', sort: 'number' },
    { key: 'reason', title: 'ERP.COL.REASON' },
    { key: 'supplierCreditNote', title: 'ERP.COL.CREDIT_NOTE' },
    { key: 'total', title: 'ERP.COL.AMOUNT', type: 'money', sort: 'total' },
  ];

  private readonly memo = new Memo();

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  /** Filters of the bill list: status and supplier (the supplier choices are the whole supplier list). */
  get billSelects(): FilterSelect[] {
    return this.memo.get('billSelects', [...languageOf(this.translate), this.suppliers], () => [
      {
        key: 'status', label: this.translate.instant('ERP.COL.STATUS'), all: this.translate.instant('ERP.ALL_STATUSES'),
        options: ['DRAFT', 'RECEIVED', 'CANCELLED'].map(v => ({ value: v, label: v })),
      },
      {
        key: 'supplierId', label: this.translate.instant('ERP.COL.SUPPLIER'),
        all: this.translate.instant('ERP.ALL_SUPPLIERS'),
        options: asList(this.suppliers).map(s => ({ value: String(s.id), label: s.name })),
      },
    ]);
  }

  /** Until a line's unit is known, its quantity could be saved as tablets when strips were meant. */
  get unitsKnown(): boolean {
    return this.entry.lines.every(l => !l.productId || l.unit !== null);
  }

  ngOnInit() {
    this.canManage = this.erp.can('purchasing.manage');
    this.erp.get('/catalog/products').subscribe(p => this.products = p);
    this.loadSuppliers();
    this.load();
  }

  ngOnDestroy() {
    [this.billList, this.supplierList, this.returnList, this.expiryList].forEach(l => l.close());
  }

  show(tab: PurchasingTab) {
    this.tab = tab;
    this.bill = null;
    this.statement = null;
    this.load();
  }

  load() {
    const done = () => this.loading = false;
    this.loading = true;
    if (this.tab === 'bills') {
      this.billList.load();
      done();
    } else if (this.tab === 'returns') {
      this.returnList.load();
      done();
    } else if (this.tab === 'suppliers') {
      this.supplierList.load();
      this.loadSuppliers(done);
    } else if (this.tab === 'expiry') {
      this.expiryList.load();
      done();
      this.erp.get('/inventory/expiry', { days: 0 }).subscribe(e => this.expired = asList(e?.rows).filter(x => x.state === 'EXPIRED'));
    } else {
      done();
    }
  }

  loadSuppliers(then?: () => void) {
    this.erp.get('/purchasing/suppliers').subscribe(s => {
 this.suppliers = s; if (then) {
 then();
}
});
  }

  openBill(e: { action: string; row: any }) {
    this.erp.get(`/purchasing/invoices/${e.row.id}`).subscribe(b => {
      this.bill = b;
      this.returning = {};
      this.returnReason = '';
    });
  }

  receive() {
    this.erp.post(`/purchasing/invoices/${this.bill.id}/receive`, {}).subscribe(b => {
      this.bill = b;
      this.toastr.success(this.translate.instant('ERP.PUR.RECEIVED'));
      this.load();
    }, e => this.error(e));
  }

  cancelBill() {
    this.erp.post(`/purchasing/invoices/${this.bill.id}/cancel`, {}).subscribe(b => {
 this.bill = b; this.load();
},
      e => this.error(e));
  }

  sendBack() {
    const lines = Object.keys(this.returning).filter(k => this.returning[k] > 0)
      .map(k => ({ invoiceLineId: +k, quantity: this.returning[k] }));
    this.erp.post('/purchasing/returns', { invoiceId: this.bill.id, reason: this.returnReason, lines }).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.PUR.RETURNED'));
      this.openBill({ action: 'open', row: this.bill });
    }, e => this.error(e));
  }

  sendExpired() {
    const lines = Object.keys(this.expirySend).filter(k => this.expirySend[k] > 0)
      .map(k => ({ batchId: +k, quantity: this.expirySend[k] }));
    this.erp.post('/purchasing/expiry-returns', { supplierId: this.expirySupplier, lines }).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.XR.SENT'));
      this.expirySend = {};
      this.load();
    }, e => this.error(e));
  }

  onExpiryAction(e: { action: string; row: any }) {
    if (e.action === 'reject') {
      this.erp.post(`/purchasing/expiry-returns/${e.row.id}/reject`, {}).subscribe(() => this.load(), x => this.error(x));
    } else {
      this.crediting = e.row;
      this.credit = { creditNoteNo: '', taxable: e.row.costValue, tax: 0 };
    }
  }

  saveCredit() {
    this.erp.post(`/purchasing/expiry-returns/${this.crediting.id}/credit`, this.credit).subscribe(() => {
      this.crediting = null;
      this.toastr.success(this.translate.instant('ERP.SAVED'));
      this.load();
    }, e => this.error(e));
  }

  /** Medicines are bought by the strip: a line starts in it, and the rate and MRP are for one of its unit. */
  /** The product of a line, as the picker shows it, from those found so far. */
  productOf(productId: number): any {
    return productId ? this.products.find(p => p.productId === productId) ?? null : null;
  }

  /** A product found by searching (ADR 0050: the bill no longer lists only the first 100 products). */
  pickProduct(line: any, product: any) {
    if (!this.products.some(p => p.productId === product.productId)) {
      this.products = [...this.products, product];
    }
    this.chooseProduct(line, product.productId);
  }

  chooseProduct(line: any, productId: number) {
    Object.assign(line, { productId, unit: null, units: [], unitsFailed: false });
    const base: PackUnit = { code: this.products.find(p => p.productId === productId)?.baseUnit || '', factor: 1 };
    // another product may have been chosen since
    const current = () => line.productId === productId;
    this.erp.getQuietly(`/catalog/products/${productId}/units`).subscribe(units => {
      if (current()) {
        const packs = asList<any>(units).filter(u => u.factor > 1).map(u => ({ code: u.unitCode, factor: u.factor }));
        line.units = [base, ...packs];
        line.unit = (usualPack(packs) || base).code;
      }
    }, () => {
      // the unit stays unknown, so the bill cannot be saved: the line offers another try
      if (current()) {
        line.unitsFailed = true;
      }
    });
  }

  addLine() {
    this.entry.lines.push(this.emptyLine());
  }

  removeLine(i: number) {
    this.entry.lines.splice(i, 1);
  }

  /** Enter on the last field of the last line adds a line, as on a paper bill. */
  lastFieldEnter(i: number) {
    if (i === this.entry.lines.length - 1) {
      this.addLine();
    }
  }

  lineAmount(l: any): number {
    const gross = (+l.quantity || 0) * (+l.rate || 0);
    return gross - gross * (+l.discountPercent || 0) / 100;
  }

  get entryTotal(): number {
    return this.entry.lines.reduce((s, l) => s + this.lineAmount(l), 0);
  }

  saveDraft() {
    const body = { ...this.entry, lines: this.entry.lines.filter(l => l.productId)
      .map(l => ({ ...l, units: undefined, unitsFailed: undefined })) };
    this.erp.post('/purchasing/invoices', body).subscribe(b => {
      this.toastr.success(this.translate.instant('ERP.PUR.DRAFTED'));
      this.entry = this.emptyBill();
      this.tab = 'bills';
      this.load();
      this.bill = b;
    }, e => this.error(e));
  }

  addSupplier() {
    this.erp.post('/purchasing/suppliers', this.supplier).subscribe(() => {
      this.supplier = this.emptySupplier();
      this.loadSuppliers();
      this.toastr.success(this.translate.instant('ERP.SAVED'));
    }, e => this.error(e));
  }

  onSupplierAction(e: { action: string; row: any }) {
    this.erp.get(`/purchasing/suppliers/${e.row.id}/statement`).subscribe(s => this.statement = { ...s, name: e.row.name });
  }

  private emptyBill() {
    return { supplierId: null, supplierInvoiceNo: '', invoiceDate: new Date().toISOString().substring(0, 10),
      roundOff: 0, notes: '', lines: [this.emptyLine()] };
  }

  private emptyLine() {
    return { productId: null, batchNo: '', expiryDate: null, mrp: null, sellingPrice: null, quantity: 1,
      freeQuantity: 0, unit: null, units: [], unitsFailed: false, rate: null, discountPercent: 0 };
  }

  private emptySupplier() {
    return { name: '', gstin: '', stateCode: '', phone: '', drugLicence: '', paymentTermsDays: 30, openingBalance: 0 };
  }

  private error(e: any) {
    this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED'));
  }
}
