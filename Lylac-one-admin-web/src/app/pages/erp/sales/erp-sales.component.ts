import { Component, ElementRef, OnDestroy, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { of, Subject, Subscription, timer } from 'rxjs';
import { catchError, map, switchMap } from 'rxjs/operators';

import { ErpService } from '../services/erp.service';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';

type SalesTab = 'counter' | 'invoices' | 'customers' | 'returns' | 'register';

/**
 * Sales (plan V6.1 to V6.6, V6.8): the counter (open a session, pick medicines, take payment), the
 * invoices with their PDF, customer accounts with what they owe, returns with inspection, and the
 * Schedule H1 register.
 */
@Component({
  selector: 'ngx-erp-sales',
  templateUrl: './erp-sales.component.html',
  styleUrls: ['../erp-page.scss', './erp-sales.component.scss'],
  standalone: false,
})
export class ErpSalesComponent implements OnInit, OnDestroy {
  tab: SalesTab = 'counter';
  loading = false;
  canSell = false;
  canReturn = false;
  canManageCustomers = false;

  session: any = null;
  openFloat = 0;
  counterName = 'Counter 1';
  search = '';
  found: any[] = [];
  /** The result Enter would add. */
  highlighted = 0;
  /** Customer, payment and optional prescription fields: defaults apply until the cashier opens them. */
  showDetails = false;
  quoting = false;
  selling = false;
  cart: any[] = [];
  quote: any = null;
  customerId: number = null;
  payments: any[] = [{ method: 'CASH', amount: null, reference: '' }];
  rx = { prescriberName: '', prescriberRegistration: '', patientName: '', prescriptionRef: '' };
  lastInvoice: any = null;

  invoices: any[] = [];
  invoice: any = null;
  returning: { [lineId: number]: number } = {};
  returnReason = '';
  refundMethod = 'CASH';
  customers: any[] = [];
  customer = this.emptyCustomer();
  statement: any = null;
  returns: any[] = [];
  inspecting: any = null;
  decisions: { [lineId: number]: string } = {};
  register: any[] = [];

  invoiceColumns: ErpColumn[] = [
    { key: 'invoiceDate', title: 'ERP.COL.DATE', type: 'date' },
    { key: 'number', title: 'ERP.COL.NUMBER' },
    { key: 'channel', title: 'ERP.SAL.CHANNEL', type: 'badge' },
    { key: 'customerName', title: 'ERP.SAL.CUSTOMER' },
    { key: 'taxableTotal', title: 'ERP.GST.TAXABLE', type: 'money' },
    { key: 'taxTotal', title: 'GST', type: 'money' },
    { key: 'grandTotal', title: 'ERP.COL.AMOUNT', type: 'money' },
    { key: 'creditAmount', title: 'ERP.SAL.ON_CREDIT', type: 'money' },
  ];
  invoiceActions: ErpRowAction[] = [{ id: 'open', label: 'ERP.OPEN' }];
  lineColumns: ErpColumn[] = [
    { key: 'productName', title: 'ERP.COL.PRODUCT' },
    { key: 'drugSchedule', title: 'ERP.COL.SCHEDULE' },
    { key: 'batchNo', title: 'ERP.COL.BATCH' },
    { key: 'expiryDate', title: 'ERP.COL.EXPIRY', type: 'date' },
    { key: 'quantity', title: 'ERP.COL.QUANTITY', type: 'number' },
    { key: 'unitPrice', title: 'ERP.COL.PRICE', type: 'money' },
    { key: 'discountPercent', title: 'ERP.COL.DISC', type: 'number' },
    { key: 'tax.taxableValue', title: 'ERP.GST.TAXABLE', type: 'money' },
    { key: 'tax.total', title: 'ERP.COL.AMOUNT', type: 'money' },
    { key: 'returnedQuantity', title: 'ERP.COL.RETURNED', type: 'number' },
  ];
  customerColumns: ErpColumn[] = [
    { key: 'name', title: 'ERP.COL.NAME' },
    { key: 'phone', title: 'ERP.COL.PHONE' },
    { key: 'gstin', title: 'ERP.F.GSTIN' },
    { key: 'creditLimit', title: 'ERP.SAL.CREDIT_LIMIT', type: 'money' },
    { key: 'creditDays', title: 'ERP.COL.TERMS', type: 'number' },
    { key: 'owed', title: 'ERP.SAL.OWES', type: 'money' },
  ];
  customerActions: ErpRowAction[] = [{ id: 'statement', label: 'ERP.PUR.STATEMENT' }];
  statementColumns: ErpColumn[] = [
    { key: 'date', title: 'ERP.COL.DATE', type: 'date' },
    { key: 'number', title: 'ERP.COL.NUMBER' },
    { key: 'narration', title: 'ERP.COL.NARRATION' },
    { key: 'debit', title: 'ERP.COL.DEBIT', type: 'money' },
    { key: 'credit', title: 'ERP.COL.CREDIT', type: 'money' },
    { key: 'balance', title: 'ERP.COL.BALANCE', type: 'money' },
  ];
  returnColumns: ErpColumn[] = [
    { key: 'returnDate', title: 'ERP.COL.DATE', type: 'date' },
    { key: 'number', title: 'ERP.COL.NUMBER' },
    { key: 'reason', title: 'ERP.COL.REASON' },
    { key: 'refundMethod', title: 'ERP.SAL.REFUND' },
    { key: 'total', title: 'ERP.COL.AMOUNT', type: 'money' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
  ];
  returnActions: ErpRowAction[] = [{ id: 'inspect', label: 'ERP.SAL.INSPECT' }];
  registerColumns: ErpColumn[] = [
    { key: 'invoiceDate', title: 'ERP.COL.DATE', type: 'date' },
    { key: 'invoiceNumber', title: 'ERP.COL.NUMBER' },
    { key: 'patientName', title: 'ERP.SAL.PATIENT' },
    { key: 'prescriberName', title: 'ERP.SAL.PRESCRIBER' },
    { key: 'prescriberRegistration', title: 'ERP.SAL.REGISTRATION' },
    { key: 'productName', title: 'ERP.COL.PRODUCT' },
    { key: 'drugSchedule', title: 'ERP.COL.SCHEDULE' },
    { key: 'batchNo', title: 'ERP.COL.BATCH' },
    { key: 'quantity', title: 'ERP.COL.QUANTITY', type: 'number' },
  ];

  private readonly queries$ = new Subject<string>();
  private readonly subs = new Subscription();
  /** The text the shown results belong to. */
  private foundFor = '';
  private addWhenFound = false;
  private finishWhenQuoted = false;
  private quoteRun = 0;

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService,
    private host: ElementRef<HTMLElement>) { }

  get canComplete(): boolean {
    return !!this.quote && !this.quoting && !this.selling && this.paid === this.quote.grandTotal;
  }

  get needsRx(): boolean {
    const scheduled = ['H', 'H1', 'X'];
    return this.cart.some(l => l.prescriptionRequired || scheduled.includes((l.drugSchedule || '').toUpperCase()));
  }

  get customerName(): string {
    return this.customers.find(c => c.id === this.customerId)?.name;
  }

  get paymentSummary(): string {
    const keys = new Map([['CASH', 'ERP.SAL.CASH'], ['CARD', 'ERP.SAL.CARD'], ['CREDIT', 'ERP.SAL.ON_ACCOUNT']]);
    return this.payments
      .map(p => keys.has(p.method) ? this.translate.instant(keys.get(p.method)) : p.method)
      .join(' + ');
  }

  get paid(): number {
    return this.payments.reduce((s, p) => s + (+p.amount || 0), 0);
  }

  ngOnInit() {
    this.canSell = this.erp.can('pos.sell');
    this.canReturn = this.erp.can('sales.return');
    this.canManageCustomers = this.erp.can('customers.manage');
    this.tab = this.canSell ? 'counter' : 'invoices';
    // search as the cashier types; a newer keystroke drops the older request
    this.subs.add(this.queries$.pipe(
      switchMap(q => !q ? of({ q, products: [] }) : timer(200).pipe(
        switchMap(() => this.erp.get('/sales/pos/products', { q })),
        map((products: any[]) => ({ q, products })),
        catchError(() => of({ q, products: [] })),
      )),
    ).subscribe(r => this.showFound(r.q, r.products)));
    this.loadCustomers();
    this.load();
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  show(tab: SalesTab) {
    this.tab = tab;
    this.invoice = null;
    this.statement = null;
    this.inspecting = null;
    this.load();
  }

  load() {
    const done = () => this.loading = false;
    this.loading = true;
    if (this.tab === 'counter') {
      this.erp.get('/sales/pos/session').subscribe(s => {
 this.session = s.open ? s.session : null; done();
 if (this.session) {
 this.focus('search');
}
}, done);
    } else if (this.tab === 'invoices') {
      this.erp.get('/sales/invoices').subscribe(i => {
 this.invoices = i; done();
}, done);
    } else if (this.tab === 'customers') {
      this.loadCustomers(done);
    } else if (this.tab === 'returns') {
      this.erp.get('/sales/returns').subscribe(r => {
 this.returns = r; done();
}, done);
    } else {
      this.erp.get('/sales/schedule-register').subscribe(r => {
 this.register = r; done();
}, done);
    }
  }

  loadCustomers(then?: () => void) {
    this.erp.get('/sales/customers').subscribe(c => {
 this.customers = c; if (then) {
 then();
}
});
  }

  // counter

  openSession() {
    this.erp.post('/sales/pos/sessions', { counterName: this.counterName, openingFloat: this.openFloat })
      .subscribe(s => {
        this.session = s;
        this.focus('search');
      }, e => this.error(e));
  }

  closeSession() {
    this.erp.post(`/sales/pos/sessions/${this.session.id}/close`, {}).subscribe(s => {
      this.toastr.success(this.translate.instant('ERP.SAL.CLOSED', { cash: s.expectedCash }));
      this.session = null;
    }, e => this.error(e));
  }

  onSearch(text: string) {
    this.search = text;
    this.addWhenFound = false;
    this.queries$.next(text.trim());
  }

  move(event: Event, step: number) {
    event.preventDefault();
    this.highlighted = Math.min(Math.max(this.highlighted + step, 0), Math.max(this.found.length - 1, 0));
  }

  /** Enter or Tab in the search box: add the medicine, or go on to payment when the box is empty. */
  onSearchNext(event: Event) {
    const q = this.search.trim();
    if (!q) {
      if (this.cart.length) {
        event.preventDefault();
        this.finish();
      }
      return;
    }
    event.preventDefault();
    if (this.foundFor === q) {
      this.addHighlighted();
    } else {
      // typed or scanned faster than the search answers
      this.addWhenFound = true;
    }
  }

  /** Enter or Tab on a quantity goes back to the search box for the next medicine. */
  onQuantityNext(event: Event) {
    event.preventDefault();
    this.focus('search');
  }

  onPrescriptionNext(event: Event, next: string) {
    event.preventDefault();
    if (next === 'sell') {
      this.finish();
    } else {
      this.focus(next);
    }
  }

  add(p: any) {
    let index = this.cart.findIndex(l => l.productId === p.productId);
    if (index >= 0) {
      this.cart[index].quantity++;
    } else {
      index = this.cart.push({ productId: p.productId, name: p.name, quantity: 1, discountPercent: 0,
        available: p.available, drugSchedule: p.drugSchedule, prescriptionRequired: p.prescriptionRequired }) - 1;
    }
    this.onSearch('');
    this.reprice();
    this.focus(`qty-${index}`);
  }

  remove(i: number) {
    this.cart.splice(i, 1);
    this.reprice();
    this.focus('search');
  }

  reprice() {
    const run = ++this.quoteRun;
    if (!this.cart.length) {
      this.quote = null;
      this.quoting = false;
      this.finishWhenQuoted = false;
      return;
    }
    this.quoting = true;
    this.erp.post('/sales/pos/quote', { customerId: this.customerId, lines: this.saleLines() }).subscribe(q => {
      if (run !== this.quoteRun) {
        return;
      }
      this.quoting = false;
      this.quote = q;
      if (this.payments.length === 1) {
        this.payments[0].amount = q.grandTotal;
      }
      if (this.finishWhenQuoted) {
        this.finishWhenQuoted = false;
        this.finish();
      }
    }, e => {
      if (run !== this.quoteRun) {
        return;
      }
      this.quoting = false;
      this.quote = null;
      this.finishWhenQuoted = false;
      this.error(e);
    });
  }

  /** Puts the cursor on whatever is still needed: required prescription details, else the sale button. */
  finish() {
    if (this.quoting) {
      this.finishWhenQuoted = true;
    } else if (this.quote?.prescriptionNeeded && !(this.rx.prescriberName && this.rx.patientName)) {
      this.focus(this.rx.prescriberName ? 'patient' : 'prescriber');
    } else {
      this.focus('sell');
    }
  }

  addPayment() {
    this.payments.push({ method: 'UPI', amount: null, reference: '' });
  }

  sell() {
    if (!this.canComplete) {
      return;
    }
    this.selling = true;
    const body: any = { sessionId: this.session.id, customerId: this.customerId, lines: this.saleLines(),
      payments: this.payments.filter(p => +p.amount > 0) };
    if (this.rx.prescriberName || this.rx.patientName) {
      body.prescription = this.rx;
    }
    this.erp.post('/sales/pos/sales', body).subscribe(inv => {
      this.lastInvoice = inv;
      this.toastr.success(this.translate.instant('ERP.SAL.SOLD', { number: inv.number }));
      this.cart = [];
      this.quote = null;
      this.selling = false;
      this.showDetails = false;
      this.onSearch('');
      this.customerId = null;
      this.payments = [{ method: 'CASH', amount: null, reference: '' }];
      this.rx = { prescriberName: '', prescriberRegistration: '', patientName: '', prescriptionRef: '' };
      this.load();
    }, e => {
      this.selling = false;
      this.error(e);
    });
  }

  pdf(invoiceId: number, format: string) {
    this.erp.blob(`/sales/invoices/${invoiceId}/pdf`, { format }).subscribe(b => {
      const url = URL.createObjectURL(b);
      window.open(url, '_blank');
    }, e => this.error(e));
  }

  // invoices and returns

  openInvoice(e: { action: string; row: any }) {
    this.erp.get(`/sales/invoices/${e.row.id}`).subscribe(i => {
      this.invoice = i;
      this.returning = {};
      this.returnReason = '';
    });
  }

  takeBack() {
    const lines = Object.keys(this.returning).filter(k => this.returning[k] > 0)
      .map(k => ({ invoiceLineId: +k, quantity: this.returning[k] }));
    const body = { invoiceId: this.invoice.id, reason: this.returnReason, refundMethod: this.refundMethod,
      sessionId: this.session?.id, lines };
    this.erp.post('/sales/returns', body).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.SAL.RETURNED'));
      this.openInvoice({ action: 'open', row: this.invoice });
    }, e => this.error(e));
  }

  onReturnAction(e: { action: string; row: any }) {
    this.inspecting = e.row;
    this.decisions = {};
    e.row.lines.forEach(l => this.decisions[l.id] = l.disposition || 'QUARANTINE');
  }

  inspect() {
    const body = Object.keys(this.decisions).map(k => ({ returnLineId: +k, disposition: this.decisions[k] }));
    this.erp.post(`/sales/returns/${this.inspecting.id}/inspect`, body).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.SAL.INSPECTED'));
      this.inspecting = null;
      this.load();
    }, e => this.error(e));
  }

  // customers

  addCustomer() {
    this.erp.post('/sales/customers', this.customer).subscribe(() => {
      this.customer = this.emptyCustomer();
      this.loadCustomers();
      this.toastr.success(this.translate.instant('ERP.SAVED'));
    }, e => this.error(e));
  }

  onCustomerAction(e: { action: string; row: any }) {
    this.erp.get(`/sales/customers/${e.row.id}/statement`).subscribe(s => this.statement = { ...s, name: e.row.name });
  }

  private showFound(q: string, products: any[]) {
    this.found = products;
    this.foundFor = q;
    this.highlighted = Math.max(0, products.findIndex(p => p.available > 0));
    if (this.addWhenFound) {
      this.addWhenFound = false;
      this.addHighlighted();
    }
  }

  private addHighlighted() {
    const p = this.found[this.highlighted];
    if (p && p.available > 0) {
      this.add(p);
    }
  }

  private focus(name: string) {
    // after the view has drawn the field
    setTimeout(() => {
      const el = this.host.nativeElement.querySelector<HTMLInputElement>(`[data-pos="${name}"]`);
      el?.focus();
      el?.select?.();
    });
  }

  private saleLines() {
    return this.cart.map(l => ({ productId: l.productId, quantity: l.quantity, discountPercent: l.discountPercent }));
  }

  private emptyCustomer() {
    return { name: '', phone: '', email: '', gstin: '', stateCode: '', creditAllowed: false, creditLimit: 0,
      creditDays: 30 };
  }

  private error(e: any) {
    this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED'));
  }
}
