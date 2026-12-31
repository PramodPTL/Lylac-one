import { Component, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn } from '../shared/erp-table.component';
import { localDay, monthStart, returnPeriod } from '../shared/local-day';

type GstTab = 'MONTH' | 'SALES' | 'PURCHASES' | 'CLASSES' | 'SETTINGS';

/**
 * The GST section (GST fix plan phase 8): a GSTIN and month picked above five tabs. This month: what is due and what
 * needs fixing; Sales: the GSTR-1 sections, each opening its bills; Purchases and ITC: credit lines and GSTR-2B
 * matching; Tax classes; Settings. Nothing is filed from here (D17).
 */
@Component({
  selector: 'ngx-erp-gst',
  templateUrl: './erp-gst.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpGstComponent implements OnInit {
  registration: any = null;
  rates: any[] = [];
  loading = true;
  canManage = false;
  rate = { hsnCode: '', rate: 5, cessRate: 0, category: 'TAXABLE', effectiveFrom: localDay(), note: '' };
  preview = { hsnCode: '', rate: null, amount: 112, inclusive: true, otherState: '', sale: true };
  result: any = null;
  categories = ['TAXABLE', 'NIL', 'EXEMPT'];

  rateColumns: ErpColumn[] = [
    { key: 'hsnCode', title: 'ERP.COL.HSN' },
    { key: 'rate', title: 'ERP.COL.GST_RATE', type: 'number' },
    { key: 'cessRate', title: 'ERP.COL.CESS_RATE', type: 'number' },
    { key: 'category', title: 'ERP.COL.CATEGORY', type: 'badge' },
    { key: 'effectiveFrom', title: 'ERP.COL.FROM', type: 'date' },
    { key: 'effectiveTo', title: 'ERP.COL.TO', type: 'date' },
    { key: 'note', title: 'ERP.COL.NOTE' },
  ];
  branchColumns: ErpColumn[] = [
    { key: 'code', title: 'ERP.COL.CODE' },
    { key: 'name', title: 'ERP.COL.NAME' },
    { key: 'stateCode', title: 'ERP.COL.STATE' },
  ];

  // GST fix plan phase 2: the platform's tax classes, and products that still need a class or an HSN code
  taxClasses: any[] = [];
  needs: any[] = [];
  needsLoading = false;
  picked = new Set<number>();
  assignTo: number = null;
  assignHsn = '';
  classColumns: ErpColumn[] = [
    { key: 'name', title: 'ERP.COL.NAME' },
    { key: 'code', title: 'ERP.COL.CODE' },
    { key: 'current.rate', title: 'ERP.GST.RATE_TODAY', type: 'number' },
    { key: 'current.category', title: 'ERP.COL.CATEGORY', type: 'badge' },
    { key: 'current.effectiveFrom', title: 'ERP.COL.FROM', type: 'date' },
  ];

  // GST fix plan phase 3: one registration per state, and the branch each belongs to
  regs: any = null;
  review: any = null;
  newReg = { gstin: '', tradeName: '' };
  regColumns: ErpColumn[] = [
    { key: 'stateCode', title: 'ERP.COL.STATE' },
    { key: 'stateName', title: 'ERP.COL.NAME' },
    { key: 'gstin', title: 'ERP.F.GSTIN' },
    { key: 'tradeName', title: 'ERP.GST.TRADE_NAME' },
    { key: 'activeFrom', title: 'ERP.COL.FROM', type: 'date' },
    { key: 'activeTo', title: 'ERP.COL.TO', type: 'date' },
  ];

  returns: any = null;
  retFrom = monthStart();
  retTo = localDay();
  /** GST fix plan phase 7: a return is for one GSTIN (empty: the home one) and one month or quarter. */
  retRegistration = '';
  retMonth = localDay().substring(0, 7);
  retQuarter = false;
  sections = ['b2b', 'b2cl', 'b2cs', 'cdnr', 'cdnur', 'hsn-b2b', 'hsn-b2c', 'nil', 'docs', 'inward', 'debit-notes',
    'expenses', 'supplier-credits', 'itc-reversals'];
  csvSection = 'b2b';

  // GST fix plan phase 8: the tabs, the rows behind a figure, and GSTR-2B matching
  readonly tabs: GstTab[] = ['MONTH', 'SALES', 'PURCHASES', 'CLASSES', 'SETTINGS'];
  tab: GstTab = 'MONTH';
  drill: { title: string; rows: any[]; what?: string } = null;
  match: any = null;
  canMatch = false;
  readonly matchKeys = ['MATCHED', 'NEAR', 'CONFIRMED', 'NOT_IN_BOOKS', 'MISSING'];

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  /** What needs fixing before the return, from the report and the GST settings. */
  get problems(): { key: string; params?: any; serious?: boolean }[] {
    const out: { key: string; params?: any; serious?: boolean }[] = [];
    const r = this.returns;
    if (!r) {
      return out;
    }
    if (!r.booksMatch) {
      out.push({ key: 'ERP.GSTR.P_BOOKS', serious: true });
    }
    if (r.unassignedDocuments > 0) {
      out.push({ key: 'ERP.GSTR.UNASSIGNED', params: { n: r.unassignedDocuments }, serious: true });
    }
    const pending = (r.inward ?? []).filter((d: any) => d.status === 'PENDING' || d.status === 'MISMATCHED').length;
    if (pending) {
      out.push({ key: 'ERP.GSTR.P_PENDING', params: { n: pending } });
    }
    if (this.match?.counts?.NEAR) {
      out.push({ key: 'ERP.GSTR.P_NEAR', params: { n: this.match.counts.NEAR } });
    }
    if (this.match?.counts?.MISSING) {
      out.push({ key: 'ERP.GSTR.P_MISSING', params: { n: this.match.counts.MISSING } });
    }
    if (this.needs.length) {
      out.push({ key: 'ERP.GSTR.P_PRODUCTS', params: { n: this.needs.length } });
    }
    const unlinked = (this.regs?.branches ?? []).filter((b: any) => b.needsRegistration).length;
    if (unlinked) {
      out.push({ key: 'ERP.GSTR.P_BRANCHES', params: { n: unlinked }, serious: true });
    }
    if (this.registration && !this.registration.deliveryGstTreatment) {
      out.push({ key: 'ERP.GST.DELIVERY_WARNING' });
    }
    return out;
  }

  /** The usual due dates of the period's returns; the CA confirms them, and the government can extend them. */
  get dueDates(): { key: string; params: any }[] {
    const r = this.returns;
    if (!r) {
      return [];
    }
    const end = new Date(r.to + 'T00:00:00');
    const next = (day: number) => localDay(new Date(end.getFullYear(), end.getMonth() + 1, day));
    if (r.scheme === 'COMPOSITION') {
      return [{ key: 'ERP.GSTR.DUE_CMP08', params: { date: next(18) } }];
    }
    if (r.periodKind === 'QUARTER') {
      return [{ key: 'ERP.GSTR.DUE_GSTR1', params: { date: next(13) } },
        { key: 'ERP.GSTR.DUE_GSTR3B_Q', params: { a: next(22), b: next(24) } }];
    }
    return [{ key: 'ERP.GSTR.DUE_GSTR1', params: { date: next(11) } },
      { key: 'ERP.GSTR.DUE_GSTR3B', params: { date: next(20) } }];
  }

  /** The credit lines of the Purchases and ITC tab, each opening its bills where it has any. */
  get itcLines(): { label: string; a: any; drill?: string }[] {
    const r = this.returns;
    return !r ? [] : [
      { label: 'ERP.GSTR.INPUT_TAX', a: r.inputTax, drill: 'inward' },
      { label: 'ERP.GSTR.ITC_REVERSED', a: r.itcReversed, drill: 'itc-reversals' },
      { label: 'ERP.GSTR.ITC_PENDING', a: r.itcPending, drill: 'pending' },
      { label: 'ERP.GSTR.ITC_BLOCKED', a: r.itcBlocked, drill: 'blocked' },
      { label: 'ERP.GSTR.ITC_USABLE', a: r.itcUsable, drill: 'usable' },
    ];
  }

  ngOnInit() {
    this.canManage = this.erp.can('gst.manage');
    this.canMatch = this.erp.can('purchasing.manage');
    this.erp.get('/gst/registration').subscribe(r => this.registration = r);
    this.loadRegistrations();
    this.load();
    this.loadClasses();
  }

  /** How GST applies to delivery charges; chosen with the chartered accountant (GST fix plan S4). */
  setDelivery(treatment: string) {
    if (!treatment) {
      return;
    }
    this.erp.put('/gst/delivery-treatment', { treatment }).subscribe(r => {
      this.registration = r;
      this.toastr.success(this.translate.instant('ERP.SAVED'));
    }, e => this.error(e));
  }

  loadRegistrations() {
    this.erp.get('/gst/registrations').subscribe(r => this.regs = r);
    this.erp.get('/gst/registrations/review').subscribe(r => this.review = r);
  }

  addRegistration() {
    this.erp.post('/gst/registrations', this.newReg).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.GST.REG_ADDED'));
      this.newReg = { gstin: '', tradeName: '' };
      this.loadRegistrations();
    }, e => this.error(e));
  }

  link(branchId: number, registrationId: string) {
    this.erp.put(`/gst/registrations/branches/${branchId}`, { registrationId: registrationId ? +registrationId : null })
      .subscribe(r => {
        this.regs = r;
        this.toastr.success(this.translate.instant('ERP.GST.REG_LINKED'));
      }, e => this.error(e));
  }

  loadClasses() {
    this.erp.getQuietly('/gst/tax-classes').subscribe(list => this.taxClasses = Array.isArray(list) ? list : [],
      () => this.taxClasses = []);
    this.needsLoading = true;
    this.erp.getQuietly('/gst/needs-details').subscribe(list => {
      this.needs = Array.isArray(list) ? list : [];
      this.picked = new Set([...this.picked].filter(id => this.needs.some(n => n.productId === id)));
      this.needsLoading = false;
    }, () => {
      this.needs = [];
      this.needsLoading = false;
    });
  }

  /** The name of a class by id, for the suggestion column. */
  className(id: number): string {
    return this.taxClasses.find(c => c.id === id)?.name ?? '';
  }

  toggle(productId: number) {
    if (this.picked.has(productId)) {
      this.picked.delete(productId);
    } else {
      this.picked.add(productId);
    }
  }

  toggleAll() {
    this.picked = this.picked.size === this.needs.length ? new Set() : new Set(this.needs.map(n => n.productId));
  }

  /** Puts the ticked products in the chosen class from today; an HSN code typed here is saved for all of them. */
  assign() {
    if (!this.picked.size || !this.assignTo) {
      return;
    }
    this.erp.post('/gst/product-classes', { productIds: [...this.picked], taxClassId: this.assignTo,
      hsnCode: this.assignHsn.trim() || null }).subscribe((r: any) => {
      this.toastr.success(this.translate.instant('ERP.GST.ASSIGNED', { count: r.assigned }));
      this.picked.clear();
      this.assignHsn = '';
      this.loadClasses();
    }, e => this.error(e));
  }

  /** Gives each product its suggested class only where its own rate, the HSN rate and the class rate agree. */
  assignAgreed() {
    this.erp.post('/gst/product-classes/agreed', {}).subscribe((r: any) => {
      this.toastr.success(this.translate.instant('ERP.GST.ASSIGNED', { count: r.assigned }));
      this.loadClasses();
    }, e => this.error(e));
  }

  load() {
    this.loading = true;
    this.erp.get('/gst/rates').subscribe(r => {
 this.rates = r; this.loading = false;
}, () => this.loading = false);
  }

  seed() {
    this.erp.post('/gst/rates/seed', {}).subscribe((r: any) => {
      this.toastr.success(this.translate.instant('ERP.GST.SEEDED', { count: r.added }));
      this.load();
    }, e => this.error(e));
  }

  addRate() {
    this.erp.post('/gst/rates', this.rate).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.SAVED'));
      this.load();
    }, e => this.error(e));
  }

  calculate() {
    const body = { ...this.preview, otherState: this.preview.otherState || null };
    this.erp.post('/gst/calculate', body).subscribe(r => this.result = r, e => this.error(e));
  }

  loadReturns() {
    this.drill = null;
    this.erp.get('/gst/returns', this.returnParams()).subscribe(r => {
      this.returns = r;
      this.load2b();
    }, e => this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED')));
  }

  show(tab: GstTab) {
    this.tab = tab;
  }

  /** Shows the rows behind a figure or a section. */
  openDrill(what: string) {
    if (this.returns) {
      this.drill = { title: 'ERP.GSTR.D_' + what.toUpperCase().replace(/-/g, '_'), rows: this.rowsOf(what), what };
    }
  }

  /** Where a row's document opens: a purchase bill or a sales invoice. */
  documentLink(row: any): { path: string; params: any } | null {
    if (row?.kind === 'PURCHASE' && row.documentId) {
      return { path: '/pages/erp/purchasing', params: { bill: row.documentId } };
    }
    if (row?.kind === 'SALE' && row.documentId) {
      return { path: '/pages/erp/sales', params: { invoice: row.documentId } };
    }
    return null;
  }

  /** Reads the chosen GSTR-2B file (JSON from the portal, or CSV) and matches it to the month's bills. */
  upload2b(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file || !this.returns?.registrationId) {
      return;
    }
    file.text().then(content => {
      const period = this.returns.from.substring(0, 7);
      const body = { registrationId: this.returns.registrationId, period, fileName: file.name, content };
      this.erp.post('/purchasing/gstr2b', body)
        .subscribe(m => {
          this.match = m;
          input.value = '';
          this.toastr.success(this.translate.instant('ERP.GSTR.TWOB_DONE'));
          this.loadReturns();
        }, e => this.error(e));
    });
  }

  /** Confirms or rejects a near match. */
  decide(line: any, answer: 'confirm' | 'reject') {
    this.erp.post(`/purchasing/gstr2b/lines/${line.id}/${answer}`, {})
      .subscribe(() => this.loadReturns(), e => this.error(e));
  }

  download(format: string, section?: string) {
    const params: any = { ...this.returnParams(), format };
    if (section) {
      params.section = section;
    }
    const ending = format === 'csv' ? `-${section}.csv` : `.${format}`;
    this.erp.blob('/gst/returns/export', params).subscribe(b => {
      const a = document.createElement('a');
      a.href = URL.createObjectURL(b);
      const gstin = this.returns?.gstin ? this.returns.gstin + '-' : '';
      a.download = `gst-${gstin}${this.retFrom}-to-${this.retTo}${ending}`;
      a.click();
    });
  }

  /** Rows of the HSN summary of one supply type (B2B or B2C). */
  count(rows: any[], type: string): number {
    return (rows ?? []).filter(r => r.supplyType === type).length;
  }

  /** Tax of one set of amounts, all heads. */
  tax(a: any): number {
    return a ? a.cgst + a.sgst + a.igst + a.cess : 0;
  }

  private rowsOf(what: string): any[] {
    const r = this.returns;
    const inward = (status: string[]) => (r.inward ?? []).filter((d: any) => status.includes(d.status));
    switch (what) {
      case 'output': return [...r.b2b, ...r.b2cl, ...r.b2cs, ...r.creditNotesRegistered, ...r.creditNotesUnregistered];
      case 'usable': return [...inward(['MATCHED']), ...r.expenses];
      case 'pending': return inward(['PENDING', 'MISMATCHED']);
      case 'blocked': return inward(['BLOCKED']);
      case 'b2b': return r.b2b;
      case 'b2cl': return r.b2cl;
      case 'b2cs': return r.b2cs;
      case 'cdnr': return r.creditNotesRegistered;
      case 'cdnur': return r.creditNotesUnregistered;
      case 'hsn-b2b': return r.hsn.filter((h: any) => h.supplyType === 'B2B');
      case 'hsn-b2c': return r.hsn.filter((h: any) => h.supplyType === 'B2C');
      case 'nil': return r.nilTable;
      case 'docs': return r.documentsIssued;
      case 'inward': return r.inward;
      case 'debit-notes': return r.debitNotes;
      case 'expenses': return r.expenses;
      case 'supplier-credits': return r.supplierCredits;
      case 'itc-reversals': return r.itcReversals;
      default: return [];
    }
  }

  private load2b() {
    this.match = null;
    if (!this.returns?.registrationId) {
      return;
    }
    const params = { registrationId: this.returns.registrationId, period: this.returns.from.substring(0, 7) };
    this.erp.get('/purchasing/gstr2b', params).subscribe(m => this.match = m, () => this.match = null);
  }

  private returnParams(): any {
    const period = returnPeriod(this.retMonth, this.retQuarter);
    this.retFrom = period.from;
    // the current period runs to today
    const today = localDay();
    this.retTo = period.to > today && period.from <= today ? today : period.to;
    const params: any = { from: this.retFrom, to: this.retTo };
    if (this.retRegistration) {
      params.registrationId = this.retRegistration;
    }
    return params;
  }

  private error(e: any) {
    this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED'));
  }
}
