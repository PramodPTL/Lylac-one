import { Component, OnDestroy, OnInit, Optional } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';
import { ApiPack, formatUnits } from '../shared/pack-units';
import { FilterSelect } from '../../shared/ui/filter-bar/filter-bar.component';
import { PagedList } from '../../shared/utils/paged-list';
import { languageOf, Memo } from '../../shared/utils/memo';
import { askOpeningItc, ITC_NEEDED } from '../shared/opening-itc';

/** A price per unit with its unit, to four places as saved: "6.6666 / TABLET". */
const perUnit = (price: number, unit: string): string =>
  price === null || price === undefined ? '' : `${+(+price).toFixed(4)}${unit ? ' / ' + unit : ''}`;

/**
 * An invoice line as the customer bought it (units plan, phase 4): "2 STRIP", the strip's MRP, and the pack the
 * return field counts in. Quantities stay in base units; a line saved before units were recorded shows numbers.
 */
export const asSold = (l: any): any => {
  const unitPacks: ApiPack[] = l.soldUnit && l.soldFactor > 1 ? [{ unitCode: l.soldUnit, factor: l.soldFactor }] : [];
  const left = l.quantity - l.returnedQuantity;
  return {
    ...l,
    unitPacks,
    quantityText: l.quantityText ?? `${l.quantity}`,
    mrpText: perUnit(l.unitMrp ?? l.mrp, l.mrpUnit ?? l.baseUnit),
    priceText: perUnit(l.unitPrice, l.baseUnit),
    returnedText: l.returnedQuantity ? formatUnits(l.returnedQuantity, l.baseUnit, unitPacks) : '',
    leftText: formatUnits(left, l.baseUnit, unitPacks),
  };
};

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
export class ErpSalesComponent implements OnInit, OnDestroy {
  tab: SalesTab = 'counter';
  loading = false;
  canSell = false;
  canReturn = false;
  canManageCustomers = false;

  /** The cashier's open counter session: cash refunds are paid from it. */
  session: any = null;

  /** Lists paged, sorted and filtered by the API (ADR 0050). */
  readonly invoiceList = new PagedList(p => this.erp.getPage('/sales/invoices', p),
    { size: 50, storageKey: 'erp.sales.invoices' });
  readonly customerList = new PagedList(p => this.erp.getPage('/sales/customers', p),
    { size: 50, sort: 'name', direction: 'asc' }); // a search here can be a customer's name: not kept
  readonly returnList = new PagedList(p => this.erp.getPage('/sales/returns', p),
    { size: 50, storageKey: 'erp.sales.returns' });
  /** Days of the Schedule H1 register; empty means the last 30 days. */
  registerDates: Record<string, string> = {};
  invoice: any = null;
  returning: { [lineId: number]: number } = {};
  returnReason = '';
  refundMethod = 'CASH';
  /** GST fix plan S4: also credit the invoice's delivery charge. */
  refundDelivery = false;
  customer = this.emptyCustomer();
  statement: any = null;
  inspecting: any = null;
  decisions: { [lineId: number]: string } = {};
  register: any[] = [];

  invoiceColumns: ErpColumn[] = [
    { key: 'invoiceDate', title: 'ERP.COL.DATE', type: 'date', sort: 'date' },
    { key: 'number', title: 'ERP.COL.NUMBER', sort: 'number' },
    { key: 'channel', title: 'ERP.SAL.CHANNEL', type: 'badge' },
    { key: 'customerName', title: 'ERP.SAL.CUSTOMER' },
    { key: 'taxableTotal', title: 'ERP.GST.TAXABLE', type: 'money' },
    { key: 'taxTotal', title: 'GST', type: 'money' },
    { key: 'grandTotal', title: 'ERP.COL.AMOUNT', type: 'money', sort: 'total' },
    { key: 'creditAmount', title: 'ERP.SAL.ON_CREDIT', type: 'money' },
  ];
  invoiceActions: ErpRowAction[] = [{ id: 'open', label: 'ERP.OPEN' }];
  lineColumns: ErpColumn[] = [
    { key: 'productName', title: 'ERP.COL.PRODUCT' },
    { key: 'batchNo', title: 'ERP.COL.BATCH' },
    { key: 'expiryDate', title: 'ERP.COL.EXPIRY', type: 'date' },
    { key: 'quantityText', title: 'ERP.COL.QUANTITY' },
    { key: 'mrpText', title: 'ERP.COL.MRP' },
    { key: 'priceText', title: 'ERP.COL.PRICE' },
    { key: 'discountPercent', title: 'ERP.COL.DISC', type: 'number' },
    { key: 'gst', title: 'ERP.NAV.GST', type: 'money' },
    { key: 'tax.total', title: 'ERP.COL.AMOUNT', type: 'money' },
    { key: 'drugSchedule', title: 'ERP.COL.SCHEDULE' },
    { key: 'returnedText', title: 'ERP.COL.RETURNED' },
  ];
  customerColumns: ErpColumn[] = [
    { key: 'name', title: 'ERP.COL.NAME', sort: 'name' },
    { key: 'phone', title: 'ERP.COL.PHONE', sort: 'phone' },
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
    { key: 'returnDate', title: 'ERP.COL.DATE', type: 'date', sort: 'date' },
    { key: 'number', title: 'ERP.COL.NUMBER', sort: 'number' },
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
    { key: 'quantityText', title: 'ERP.COL.QUANTITY' },
  ];

  private readonly memo = new Memo();

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService,
    @Optional() private route?: ActivatedRoute) { }

  /** The open invoice still has a delivery charge to credit (GST fix plan S4). */
  get hasDeliveryToRefund(): boolean {
    return (this.invoice?.charges ?? []).some((c: any) => !c.refunded);
  }

  get invoiceSelects(): FilterSelect[] {
    return this.memo.get('invoiceSelects', [...languageOf(this.translate)], () => [{
      key: 'channel', label: this.translate.instant('ERP.SAL.CHANNEL'), all: this.translate.instant('ERP.ALL_CHANNELS'),
      options: ['POS', 'ONLINE'].map(v => ({ value: v, label: v })),
    }]);
  }

  get returnSelects(): FilterSelect[] {
    return this.memo.get('returnSelects', [...languageOf(this.translate)], () => [{
      key: 'status', label: this.translate.instant('ERP.COL.STATUS'), all: this.translate.instant('ERP.ALL_STATUSES'),
      options: ['PENDING_INSPECTION', 'INSPECTED'].map(v => ({ value: v, label: v })),
    }]);
  }

  ngOnDestroy() {
    [this.invoiceList, this.customerList, this.returnList].forEach(l => l.close());
  }

  /** The register for other days (it is a complete register of those days, never cut into pages). */
  showRegister(dates: Record<string, string>) {
    this.registerDates = { ...this.registerDates, ...dates };
    this.load();
  }

  ngOnInit() {
    this.canSell = this.erp.can('pos.sell');
    this.canReturn = this.erp.can('sales.return');
    this.canManageCustomers = this.erp.can('customers.manage');
    this.tab = this.canSell ? 'counter' : 'invoices';
    // GST fix plan phase 8: a GST figure opens the invoice behind it (?invoice=id)
    const invoice = this.route?.snapshot?.queryParamMap?.get('invoice');
    if (invoice) {
      this.tab = 'invoices';
    }
    this.load();
    if (invoice) {
      this.openInvoice({ action: 'open', row: { id: +invoice } });
    }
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
      this.invoiceList.load();
      done();
    } else if (this.tab === 'customers') {
      this.loadCustomers(done);
    } else if (this.tab === 'returns') {
      this.returnList.load();
      done();
    } else {
      const dates = Object.fromEntries(Object.entries(this.registerDates).filter(([, v]) => !!v));
      this.erp.get('/sales/schedule-register', dates).subscribe(r => {
 this.register = r; done();
}, done);
    }
  }

  loadCustomers(then?: () => void) {
    this.customerList.load();
    if (then) {
      then();
    }
  }

  pdf(invoiceId: number, format: string) {
    this.erp.blob(`/sales/invoices/${invoiceId}/pdf`, { format }).subscribe(b => this.erp.open(b), e => this.error(e));
  }

  // invoices and returns

  openInvoice(e: { action: string; row: any }) {
    this.erp.get(`/sales/invoices/${e.row.id}`).subscribe(i => {
      const gst = (l: any) => l.tax ? l.tax.total - l.tax.taxableValue : null;
      this.invoice = { ...i, lines: i.lines?.map(l => ({ ...asSold(l), gst: gst(l) })) };
      this.returning = {};
      this.returnReason = '';
      this.refundDelivery = false;
    });
  }

  takeBack() {
    const lines = Object.keys(this.returning).filter(k => this.returning[k] > 0)
      .map(k => ({ invoiceLineId: +k, quantity: this.returning[k] }));
    const body = { invoiceId: this.invoice.id, reason: this.returnReason, refundMethod: this.refundMethod,
      sessionId: this.session?.id, lines, ...(this.refundDelivery ? { refundDelivery: true } : {}) };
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

  inspect(itc: { [lineId: number]: any } = null) {
    const body = Object.keys(this.decisions).map(k => ({ returnLineId: +k, disposition: this.decisions[k],
      openingItc: itc?.[+k] ?? null }));
    this.erp.postQuietly(`/sales/returns/${this.inspecting.id}/inspect`, body).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.SAL.INSPECTED'));
      this.inspecting = null;
      this.load();
    }, e => {
      // written-off units of opening stock: their input tax credit is asked for (GST fix plan E1)
      if (e?.error?.code === ITC_NEEDED && !itc) {
        const asked: { [lineId: number]: any } = {};
        for (const l of this.inspecting.lines.filter((x: any) => this.decisions[x.id] === 'WRITE_OFF')) {
          const given = askOpeningItc(this.translate, String(l.batchId));
          if (!given) {
            return;
          }
          asked[l.id] = given;
        }
        this.inspect(asked);
      } else {
        this.error(e);
      }
    });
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
