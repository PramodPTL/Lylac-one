import { Component, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn } from '../shared/erp-table.component';
import { localDay, monthStart, returnPeriod } from '../shared/local-day';

/** GST registration, dated rates and a tax preview (plan V4.1 to V4.3). Nothing is filed from here (D17). */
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

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  ngOnInit() {
    this.canManage = this.erp.can('gst.manage');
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
    this.erp.get('/gst/returns', this.returnParams()).subscribe(r => this.returns = r,
      e => this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED')));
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
