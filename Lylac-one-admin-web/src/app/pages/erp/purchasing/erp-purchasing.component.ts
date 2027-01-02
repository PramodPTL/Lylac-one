import { Component, OnDestroy, OnInit, Optional, ViewChild } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';
import { formatUnits, PackUnit, unitLabel, usualPack } from '../shared/pack-units';
import { productDetails } from '../shared/erp-product-picker.component';
import { ErpProductFormComponent } from '../catalog/product-form/erp-product-form.component';
import { ErpSupplierFormComponent } from './supplier-form/erp-supplier-form.component';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { asList } from '../../shared/utils/as-list';
import { FilterSelect } from '../../shared/ui/filter-bar/filter-bar.component';
import { PagedList } from '../../shared/utils/paged-list';
import { languageOf, Memo } from '../../shared/utils/memo';
import { of, Subject, Subscription } from 'rxjs';
import { debounceTime, map } from 'rxjs/operators';
import { localDay } from '../shared/local-day';
import { askOpeningItc, ITC_NEEDED } from '../shared/opening-itc';

/**
 * A bill line as it was typed (units plan, phase 3): 10 STRIP at the strip's rate and MRP. The quantities are kept in
 * base units, so a line saved before units were recorded shows them with today's base unit and nothing else.
 */
export const asTyped = (l: any): any => {
  const factor = l.boughtUnit && l.boughtFactor > 0 ? l.boughtFactor : 1;
  const unit = l.boughtUnit || l.baseUnit || '';
  const as = (q: number) => `${q / factor} ${unit}`.trim();
  return {
    ...l,
    boughtText: as(l.quantity),
    freeText: l.freeQuantity ? as(l.freeQuantity) : '',
    rateShown: l.boughtRate ?? l.rate,
    mrpShown: l.boughtMrp ?? l.mrp,
    unitCostText: l.unitCost == null ? '' : `${(+l.unitCost).toFixed(4)}${l.baseUnit ? ' / ' + l.baseUnit : ''}`,
    returnedText: l.returnedQuantity ? formatUnits(l.returnedQuantity, l.baseUnit, l.packs) : '',
  };
};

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
  @ViewChild(ErpProductFormComponent) productForm: ErpProductFormComponent;
  @ViewChild(ErpSupplierFormComponent) supplierForm: ErpSupplierFormComponent;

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
  /** GST fix plan B1, B3: the bill as the server works it out (tax per line, totals, gap to the printed total). */
  preview: any = null;
  readonly previewAsked = new Subject<void>();
  previewing: Subscription;
  itcReason = '';
  /** The forms over the bill: what was typed, and the line that asked for a product. */
  addingProduct: { name: string; line: any } = null;
  addingSupplier: { name: string } = null;
  supplierText = '';
  canAddProduct = false;
  canAddSupplier = false;
  readonly details = productDetails;
  readonly unitLabel = unitLabel;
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
  /** The lines of an opened bill as they were typed: the unit bought, and the rate and MRP of one of it. */
  lineColumns: ErpColumn[] = [
    { key: 'productName', title: 'ERP.COL.PRODUCT' },
    { key: 'batchNo', title: 'ERP.COL.BATCH' },
    { key: 'expiryDate', title: 'ERP.COL.EXPIRY', type: 'date' },
    { key: 'boughtText', title: 'ERP.COL.QUANTITY' },
    { key: 'freeText', title: 'ERP.COL.FREE' },
    { key: 'rateShown', title: 'ERP.PUR.RATE_PER_UNIT', type: 'money' },
    { key: 'mrpShown', title: 'ERP.PUR.MRP_PER_UNIT', type: 'money' },
    { key: 'discountPercent', title: 'ERP.COL.DISC', type: 'number' },
    { key: 'tax.taxableValue', title: 'ERP.GST.TAXABLE', type: 'money' },
    { key: 'tax.total', title: 'ERP.COL.AMOUNT', type: 'money' },
    { key: 'unitCostText', title: 'ERP.COL.UNIT_COST' },
    { key: 'returnedText', title: 'ERP.COL.RETURNED' },
  ];
  supplierColumns: ErpColumn[] = [
    { key: 'name', title: 'ERP.COL.NAME', sort: 'name' },
    { key: 'gstin', title: 'ERP.F.GSTIN' },
    { key: 'gstType', title: 'ERP.NEWS.GST_TYPE' },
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

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService,
    private confirm: ConfirmService, @Optional() private route?: ActivatedRoute) { }

  get previewTax(): { cgst: number; sgst: number; igst: number } {
    const sum = { cgst: 0, sgst: 0, igst: 0 };
    for (const l of this.preview?.lines ?? []) {
      sum.cgst += +l.tax?.cgst || 0;
      sum.sgst += +l.tax?.sgst || 0;
      sum.igst += +l.tax?.igst || 0;
    }
    return sum;
  }

  /** More than a rupee between the lines and the printed total: the bill can be saved, not received. */
  get totalOff(): boolean {
    return !!this.preview && Math.abs(+this.preview.printedDifference || 0) > 0;
  }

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

  /** Until it is known whether a typed batch exists already, no difference from it could be shown. */
  get batchesKnown(): boolean {
    return this.entry.lines.every(l => l.known !== undefined);
  }

  ngOnInit() {
    this.canManage = this.erp.can('purchasing.manage');
    this.canAddProduct = this.erp.can('products.manage');
    this.canAddSupplier = this.erp.can('suppliers.manage');
    this.previewing = this.previewAsked.pipe(debounceTime(400)).subscribe(() => this.refreshPreview());
    this.erp.get('/catalog/products').subscribe(p => this.products = p);
    this.loadSuppliers();
    this.load();
    // GST fix plan phase 8: a GST figure opens the bill behind it (?bill=id)
    const bill = this.route?.snapshot?.queryParamMap?.get('bill');
    if (bill) {
      this.openBill({ action: 'open', row: { id: +bill } });
    }
  }

  ngOnDestroy() {
    this.previewing?.unsubscribe();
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
      this.bill = { ...b, lines: asList<any>(b?.lines).map(l => asTyped(l)) };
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

  /** A quantity of a line's or batch's product with its unit, such as 8 STRIP + 7 TABLET (103). */
  units(quantity: number, row: any): string {
    return formatUnits(quantity, row.baseUnit, row.packs);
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

  /** A refused expiry return gives back the credit of its units; opening stock's is asked for (GST fix plan E2). */
  rejectExpiry(row: any, itc: any) {
    this.erp.postQuietly(`/purchasing/expiry-returns/${row.id}/reject`, itc).subscribe(() => this.load(), x => {
      if (x?.error?.code === ITC_NEEDED && !Object.keys(itc).length) {
        const asked: any = {};
        for (const l of row.lines ?? []) {
          const given = askOpeningItc(this.translate, l.batchNo);
          if (!given) {
            return;
          }
          asked[l.batchId] = given;
        }
        this.rejectExpiry(row, asked);
      } else {
        this.error(x);
      }
    });
  }

  onExpiryAction(e: { action: string; row: any }) {
    if (e.action === 'reject') {
      this.rejectExpiry(e.row, {});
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

  /** Medicines are bought by the strip: a line starts in it, and the rate and MRP are for one of its unit. */
  chooseProduct(line: any, productId: number) {
    if (productId !== line.productId) {
      // the batch field looks the number up again, among the batches of this product
      line.known = (line.batchNo ?? '').trim() ? undefined : null;
    }
    Object.assign(line, { productId, unit: null, units: [], unitsFailed: false });
    const base: PackUnit = { code: this.products.find(p => p.productId === productId)?.baseUnit || '', factor: 1 };
    // another product may have been chosen since
    const current = () => line.productId === productId;
    this.erp.getQuietly(`/catalog/products/${productId}/units`).subscribe(units => {
      if (current()) {
        const packs = asList<any>(units).filter(u => u.factor > 1).map(u => ({ code: u.unitCode, factor: u.factor }));
        line.units = [base, ...packs];
        line.unit = (usualPack(packs) || base).code;
        this.fillMrp(line);
      }
    }, () => {
      // the unit stays unknown, so the bill cannot be saved: the line offers another try
      if (current()) {
        line.unitsFailed = true;
      }
    });
  }

  // the forms over the bill: nothing entered in the bill is touched until one of them has a record to choose

  /** From the button above the items, the product goes to the first line without one, else to a new line. */
  startProduct(line: any = this.entry.lines.find(l => !l.productId) ?? null, name: string = line?.typed ?? '') {
    this.addingProduct = { name, line };
  }

  productAdded(product: any, isNew = false) {
    let line = this.addingProduct.line;
    if (!line) {
      line = this.emptyLine();
      this.entry.lines.push(line);
    }
    this.addingProduct = null;
    this.pickProduct(line, product);
    if (isNew) {
      this.toastr.success(this.translate.instant('ERP.NEWP.ADDED', { name: product.name }));
    }
  }

  readonly findSuppliers = (q: string) => {
    const text = q.toLowerCase();
    return of(asList<any>(this.suppliers).filter(s => [s.name, s.gstin, s.phone]
      .some(v => (v ?? '').toLowerCase().includes(text))));
  };

  supplierOf(id: number): any {
    return id ? asList<any>(this.suppliers).find(s => s.id === id) ?? null : null;
  }

  pickSupplier(supplier: any) {
    this.entry.supplierId = supplier.id;
    this.supplierText = '';
  }

  startSupplier(name: string) {
    this.addingSupplier = { name };
  }

  supplierAdded(supplier: any, isNew = false) {
    this.addingSupplier = null;
    if (!this.supplierOf(supplier.id)) {
      this.suppliers = [...asList<any>(this.suppliers), supplier].sort((a, b) => a.name.localeCompare(b.name));
    }
    this.pickSupplier(supplier);
    if (isNew) {
      this.toastr.success(this.translate.instant('ERP.SAVED'));
    }
  }

  // batches: a batch keeps its MRP per base unit, a line has the MRP of one of its unit

  factorOf(line: any): number {
    return line.units.find((u: PackUnit) => u.code === line.unit)?.factor ?? 1;
  }

  /** An existing batch fills its own details, all still editable; the rate is this bill's and stays. */
  pickBatch(line: any, batch: any) {
    line.expiryDate = batch.expiryDate;
    line.mrpOf = batch;
    line.mrpFilled = null;
    this.fillMrp(line);
  }

  /**
   * A new unit means another MRP: one filled from the batch is worked out again for it, while an MRP the user
   * typed stays as typed (units plan, phase 1).
   */
  unitChanged(line: any) {
    if (line.mrpOf && line.mrpFilled !== null && line.mrpFilled !== undefined && +line.mrp === line.mrpFilled) {
      this.fillMrp(line);
    }
  }

  batchMrp(line: any): number {
    return Math.round(line.known.mrp * this.factorOf(line) * 100) / 100;
  }

  /** How a line differs from the batch in stock with the same number, or null. */
  mismatch(line: any): { expiry: boolean; mrp: boolean } | null {
    const batch = line.known;
    if (!batch) {
      return null;
    }
    const expiry = !!line.expiryDate && !!batch.expiryDate && line.expiryDate !== batch.expiryDate;
    // compared the way the bill is stored: per base unit, to four decimals
    const mrp = line.unit !== null && +line.mrp > 0 && +batch.mrp > 0
      && Math.abs(+line.mrp / this.factorOf(line) - batch.mrp) > 0.0001;
    return expiry || mrp ? { expiry, mrp } : null;
  }

  /** Asks first when a batch number is in stock with another expiry or MRP. */
  checkAndSave() {
    const differing = this.entry.lines.filter(l => l.productId && this.mismatch(l));
    if (!differing.length) {
      this.saveDraft();
      return;
    }
    this.confirm.ask({
      heading: 'ERP.PUR.DIFFERS', text: 'ERP.PUR.DIFFERS_TEXT',
      confirm: 'ERP.PUR.SAVE_ANYWAY', cancel: 'UI.KEEP_EDITING',
      params: { batches: differing.map(l => l.known.batchNo).join(', ') }, danger: true,
    }).subscribe(yes => yes && this.saveDraft());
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

  /** Blocks the bill's input tax credit with a reason, or puts it back to pending (GST fix plan B4). */
  setItc(blocked: boolean) {
    this.erp.post(`/purchasing/invoices/${this.bill.id}/itc`, { blocked, reason: blocked ? this.itcReason : null })
      .subscribe(b => {
        this.bill = b;
        this.itcReason = '';
        this.toastr.success(this.translate.instant('ERP.SAVED'));
      }, e => this.error(e));
  }

  /** Asks for the worked-out bill a moment after typing stops. */
  changed() {
    this.previewAsked.next();
  }

  refreshPreview() {
    const body = this.billBody();
    if (!this.entry.supplierId || !this.entry.supplierInvoiceNo || !body.lines.length
      || body.lines.some((l: any) => !(+l.rate > 0) || !l.expiryDate || !l.batchNo || !(+l.mrp > 0) || !l.unit)) {
      this.preview = null;
      return;
    }
    this.erp.postQuietly('/purchasing/invoices/preview', body).subscribe(v => {
      this.preview = v;
      // an empty GST % takes the product's, which the server used
      const sent = this.entry.lines.filter(l => l.productId);
      (v.lines ?? []).forEach((pl: any, i: number) => {
        if (sent[i] && (sent[i].gstRate === null || sent[i].gstRate === '') && pl.tax?.rate != null) {
          sent[i].gstRate = pl.tax.rate;
        }
      });
    }, () => this.preview = null);
  }

  /** The preview's line for an entry line, matched by position among lines with a product. */
  previewLine(l: any): any {
    if (!this.preview || !l.productId) {
      return null;
    }
    return this.preview.lines?.[this.entry.lines.filter(x => x.productId).indexOf(l)] ?? null;
  }

  saveDraft() {
    const body = this.billBody();
    this.erp.post('/purchasing/invoices', body).subscribe(b => {
      this.toastr.success(this.translate.instant('ERP.PUR.DRAFTED'));
      this.entry = this.emptyBill();
      this.preview = null;
      this.tab = 'bills';
      this.load();
      this.bill = b;
    }, e => this.error(e));
  }

  /** From the form of the Suppliers tab. */
  supplierSaved() {
    this.toastr.success(this.translate.instant('ERP.SAVED'));
    this.supplierList.load();
    this.loadSuppliers();
  }

  onSupplierAction(e: { action: string; row: any }) {
    this.erp.get(`/purchasing/suppliers/${e.row.id}/statement`).subscribe(s => this.statement = { ...s, name: e.row.name });
  }

  private billBody(): any {
    return { ...this.entry, lines: this.entry.lines.filter(l => l.productId)
      .map(l => ({ ...l, units: undefined, unitsFailed: undefined, typed: undefined, known: undefined,
        mrpOf: undefined, mrpFilled: undefined, gstRate: l.gstRate === '' ? null : l.gstRate })) };
  }

  /** Fills the MRP of one of the line's unit from the batch picked, once the unit is known. */
  private fillMrp(line: any) {
    if (line.mrpOf && line.unit !== null) {
      line.mrp = Math.round(line.mrpOf.mrp * this.factorOf(line) * 100) / 100;
      line.mrpFilled = line.mrp;
    }
  }

  private emptyBill() {
    return { supplierId: null, supplierInvoiceNo: '', invoiceDate: localDay(),
      roundOff: 0, printedTotal: null, notes: '', lines: [this.emptyLine()] };
  }

  private emptyLine() {
    return { productId: null, batchNo: '', expiryDate: null, mrp: null, sellingPrice: null, quantity: 1,
      freeQuantity: 0, unit: null, units: [], unitsFailed: false, rate: null, discountPercent: 0, gstRate: null,
      typed: '', known: null, mrpOf: null, mrpFilled: null };
  }

  private error(e: any) {
    this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED'));
  }
}
