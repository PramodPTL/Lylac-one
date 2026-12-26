import { Component, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { Subscription } from 'rxjs';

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
export class ErpSalesComponent implements OnInit {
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
  cart: any[] = [];
  quote: any = null;
  customerId: number = null;
  payments: any[] = [{ method: 'CASH', amount: null, reference: '' }];
  rx = { prescriberName: '', prescriberRegistration: '', patientName: '', prescriptionRef: '' };
  lastInvoice: any = null;
  /** The sale is being saved: nothing on the bill can change or be sent again until the answer comes. */
  selling = false;
  /** One key per bill: a retry with the same key returns the invoice already made, never a second one. */
  saleKey = this.newSaleKey();
  /** The bill changed and its new price is not here yet: the total on screen is the earlier one. */
  repricing = false;

  closingCounter = false;
  closing = false;
  countedCash: number = null;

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

  private pricing: Subscription = null;

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  ngOnInit() {
    this.canSell = this.erp.can('pos.sell');
    this.canReturn = this.erp.can('sales.return');
    this.canManageCustomers = this.erp.can('customers.manage');
    this.tab = this.canSell ? 'counter' : 'invoices';
    this.loadCustomers();
    this.load();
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
      .subscribe(s => this.session = s, e => this.error(e));
  }

  /** Asks for the counted cash; the expected cash is read again, as a refund may have changed it. */
  startClosing() {
    this.countedCash = null;
    this.erp.get('/sales/pos/session').subscribe(s => {
      this.session = s.open ? s.session : null;
      this.closingCounter = !!this.session;
    }, e => this.error(e));
  }

  get cashCounted(): boolean {
    return this.countedCash !== null && this.countedCash !== undefined && String(this.countedCash) !== ''
      && +this.countedCash >= 0;
  }

  /** Counted less expected, in rupees: below 0 the drawer is short. */
  get cashDifference(): number {
    return (this.paise(this.countedCash) - this.paise(this.session?.expectedCash)) / 100;
  }

  closeSession() {
    if (this.closing || !this.cashCounted) {
      return;
    }
    this.closing = true;
    this.erp.post(`/sales/pos/sessions/${this.session.id}/close`, { countedCash: +this.countedCash }).subscribe(s => {
      this.closing = false;
      this.closingCounter = false;
      this.toastr.success(this.translate.instant('ERP.SAL.CLOSED', { cash: s.countedCash }));
      this.session = null;
    }, e => {
      this.closing = false;
      if (e?.error?.code === 'SESSION_CLOSED') {
        // an earlier try did close it: show the counter as it is
        this.closingCounter = false;
        this.load();
      }
      this.error(e);
    });
  }

  find() {
    this.erp.get('/sales/pos/products', { q: this.search }).subscribe(p => this.found = p);
  }

  add(p: any) {
    const existing = this.cart.find(l => l.productId === p.productId);
    if (existing) {
      existing.quantity++;
    } else {
      this.cart.push({ productId: p.productId, name: p.name, quantity: 1, discountPercent: 0, available: p.available,
        drugSchedule: p.drugSchedule, prescriptionRequired: p.prescriptionRequired });
    }
    this.reprice();
  }

  remove(i: number) {
    this.cart.splice(i, 1);
    this.reprice();
  }

  reprice() {
    // drop a price still on its way: it is for the bill as it was
    this.pricing?.unsubscribe();
    this.repricing = false;
    if (!this.cart.length) {
      this.quote = null;
      return;
    }
    this.repricing = true;
    const bill = { customerId: this.customerId, lines: this.saleLines() };
    this.pricing = this.erp.post('/sales/pos/quote', bill).subscribe(q => {
      this.repricing = false;
      this.quote = q;
      if (this.payments.length === 1) {
        this.payments[0].amount = q.grandTotal;
      }
    }, e => {
      // no total is better than the total of an earlier bill
      this.repricing = false;
      this.quote = null;
      this.error(e);
    });
  }

  get needsRx(): boolean {
    return this.cart.some(l => l.prescriptionRequired || ['H', 'H1', 'X'].includes((l.drugSchedule || '').toUpperCase()));
  }

  get paid(): number {
    return this.payments.reduce((s, p) => s + this.paise(p.amount), 0) / 100;
  }

  get canComplete(): boolean {
    return !this.selling && !this.repricing && !!this.quote
      && this.paise(this.paid) === this.paise(this.quote.grandTotal);
  }

  addPayment() {
    this.payments.push({ method: 'UPI', amount: null, reference: '' });
  }

  sell() {
    if (!this.canComplete) {
      return;
    }
    this.selling = true;
    const body: any = { idempotencyKey: this.saleKey, sessionId: this.session.id,
      customerId: this.customerId, lines: this.saleLines(), payments: this.payments.filter(p => +p.amount > 0) };
    if (this.rx.prescriberName || this.rx.patientName) {
      body.prescription = this.rx;
    }
    this.erp.post('/sales/pos/sales', body).subscribe(inv => {
      this.selling = false;
      this.saleKey = this.newSaleKey();
      this.lastInvoice = inv;
      this.toastr.success(this.translate.instant('ERP.SAL.SOLD', { number: inv.number }));
      this.cart = [];
      this.quote = null;
      this.found = [];
      this.search = '';
      this.customerId = null;
      this.payments = [{ method: 'CASH', amount: null, reference: '' }];
      this.rx = { prescriberName: '', prescriberRegistration: '', patientName: '', prescriptionRef: '' };
      this.load();
    }, e => {
      this.selling = false;
      if (e?.error?.code === 'SALE_KEY_REUSED') {
        // the first try did go through and the bill was changed since: the message names that invoice,
        // and only a further press sells the changed bill
        this.saleKey = this.newSaleKey();
      }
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

  private newSaleKey(): string {
    return 'pos-' + Date.now() + '-' + Math.random().toString(36).slice(2);
  }

  private paise(rupees: any): number {
    return Math.round((+rupees || 0) * 100);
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
