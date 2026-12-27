import { Component, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';

type SalesTab = 'counter' | 'invoices' | 'customers' | 'returns' | 'register';

/**
 * Sales (plan V6.1 to V6.6, V6.8): the counter (counter/), the invoices with their PDF, customer accounts
 * with what they owe, returns with inspection, and the Schedule H1 register.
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

  /** The cashier's open counter session: cash refunds are paid from it. */
  session: any = null;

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
    { key: 'batchNo', title: 'ERP.COL.BATCH' },
    { key: 'expiryDate', title: 'ERP.COL.EXPIRY', type: 'date' },
    { key: 'quantity', title: 'ERP.COL.QUANTITY', type: 'number' },
    { key: 'mrp', title: 'ERP.COL.MRP', type: 'money' },
    { key: 'unitPrice', title: 'ERP.COL.PRICE', type: 'money' },
    { key: 'discountPercent', title: 'ERP.COL.DISC', type: 'number' },
    { key: 'gst', title: 'ERP.NAV.GST', type: 'money' },
    { key: 'tax.total', title: 'ERP.COL.AMOUNT', type: 'money' },
    { key: 'drugSchedule', title: 'ERP.COL.SCHEDULE' },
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

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  ngOnInit() {
    this.canSell = this.erp.can('pos.sell');
    this.canReturn = this.erp.can('sales.return');
    this.canManageCustomers = this.erp.can('customers.manage');
    this.tab = this.canSell ? 'counter' : 'invoices';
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
    if (this.tab === 'counter') {
      return; // it loads itself
    }
    const done = () => this.loading = false;
    this.loading = true;
    if (this.tab === 'invoices') {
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

  pdf(invoiceId: number, format: string) {
    this.erp.blob(`/sales/invoices/${invoiceId}/pdf`, { format }).subscribe(b => this.erp.open(b), e => this.error(e));
  }

  // invoices and returns

  openInvoice(e: { action: string; row: any }) {
    this.erp.get(`/sales/invoices/${e.row.id}`).subscribe(i => {
      const gst = (l: any) => l.tax ? l.tax.total - l.tax.taxableValue : null;
      this.invoice = { ...i, lines: i.lines?.map(l => ({ ...l, gst: gst(l) })) };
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

  private emptyCustomer() {
    return { name: '', phone: '', email: '', gstin: '', stateCode: '', creditAllowed: false, creditLimit: 0,
      creditDays: 30 };
  }

  private error(e: any) {
    this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED'));
  }
}
