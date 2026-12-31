import { Component, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';
import { asList } from '../../shared/utils/as-list';
import { FilterSelect } from '../../shared/ui/filter-bar/filter-bar.component';
import { PagedList } from '../../shared/utils/paged-list';
import { languageOf, Memo } from '../../shared/utils/memo';
import { map } from 'rxjs/operators';
import { ErpCategoryFormComponent } from './category-form/erp-category-form.component';
import { localDay } from '../shared/local-day';

type MoneyTab = 'payments' | 'cash' | 'expenses' | 'ageing';

/**
 * Money (plan V7.1 to V7.5, V7.8): receipts from customers and payments to suppliers set against
 * their invoices, cash and bank accounts with transfers and settlements, expenses, and ageing.
 */
@Component({
  selector: 'ngx-erp-money',
  templateUrl: './erp-money.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpMoneyComponent implements OnInit, OnDestroy {
  @ViewChild(ErpCategoryFormComponent) categoryForm: ErpCategoryFormComponent;

  tab: MoneyTab = 'payments';
  loading = false;
  canManage = false;
  canExpense = false;

  accounts: any[] = [];
  customers: any[] = [];
  suppliers: any[] = [];
  /** Lists paged, sorted and filtered by the API (ADR 0050). */
  readonly paymentList = new PagedList(p => this.erp.getPage('/payments', p).pipe(
    map(page => ({ ...page, items: page.items.map(x => this.withParty(x)) }))),
  { size: 50, storageKey: 'erp.money.payments' });
  readonly transferList = new PagedList(p => this.erp.getPage('/payments/transfers', p).pipe(
    map(page => ({ ...page, items: page.items.map(x => ({ ...x,
      fromName: this.accountName(x.fromAccountId), toName: this.accountName(x.toAccountId) })) }))), { size: 20 });
  readonly expenseList = new PagedList(p => this.erp.getPage('/expenses', p).pipe(
    map(page => ({ ...page, items: page.items.map(x => this.expenseRow(x)) }))),
  { size: 50, storageKey: 'erp.money.expenses' });
  payment = this.emptyPayment();
  openDocs: any[] = [];
  allocate: { [docId: number]: number } = {};
  cashBook: any[] = [];
  transfer = { fromAccountId: null, toAccountId: null, amount: null, charges: 0, reference: '' };
  newAccount = { name: '', kind: 'BANK', bankName: '', accountLast4: '', openingBalance: 0 };
  categories: any[] = [];
  expense = this.emptyExpense();
  addingCategory = false;
  /** The accounts a new category may post to; empty for staff who may not see them. */
  chart: any[] = [];

  paymentColumns: ErpColumn[] = [
    { key: 'date', title: 'ERP.COL.DATE', type: 'date', sort: 'date' },
    { key: 'number', title: 'ERP.COL.NUMBER', sort: 'number' },
    { key: 'direction', title: 'ERP.MON.DIRECTION', type: 'badge' },
    { key: 'partyName', title: 'ERP.MON.PARTY' },
    { key: 'method', title: 'ERP.SAL.METHOD' },
    { key: 'amount', title: 'ERP.COL.AMOUNT', type: 'money', sort: 'amount' },
    { key: 'unallocated', title: 'ERP.MON.UNALLOCATED', type: 'money' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
  ];
  paymentActions: ErpRowAction[] = [{ id: 'reverse', label: 'ERP.MON.REVERSE' }];
  cashColumns: ErpColumn[] = [
    { key: 'name', title: 'ERP.COL.NAME' },
    { key: 'kind', title: 'ERP.COL.TYPE', type: 'badge' },
    { key: 'opening', title: 'ERP.MON.OPENING', type: 'money' },
    { key: 'received', title: 'ERP.MON.IN', type: 'money' },
    { key: 'paid', title: 'ERP.MON.OUT', type: 'money' },
    { key: 'closing', title: 'ERP.COL.BALANCE', type: 'money' },
  ];
  transferColumns: ErpColumn[] = [
    { key: 'date', title: 'ERP.COL.DATE', type: 'date', sort: 'date' },
    { key: 'number', title: 'ERP.COL.NUMBER' },
    { key: 'kind', title: 'ERP.COL.TYPE', type: 'badge' },
    { key: 'fromName', title: 'ERP.COL.FROM' },
    { key: 'toName', title: 'ERP.COL.TO' },
    { key: 'amount', title: 'ERP.COL.AMOUNT', type: 'money', sort: 'amount' },
    { key: 'charges', title: 'ERP.MON.CHARGES', type: 'money' },
  ];
  expenseColumns: ErpColumn[] = [
    { key: 'date', title: 'ERP.COL.DATE', type: 'date', sort: 'date' },
    { key: 'number', title: 'ERP.COL.NUMBER', sort: 'number' },
    { key: 'categoryName', title: 'ERP.MON.CATEGORY' },
    { key: 'payee', title: 'ERP.MON.PAYEE', sort: 'payee' },
    { key: 'taxableAmount', title: 'ERP.GST.TAXABLE', type: 'money' },
    { key: 'gst', title: 'GST', type: 'money' },
    { key: 'total', title: 'ERP.COL.AMOUNT', type: 'money', sort: 'total' },
    { key: 'paidState', title: 'ERP.MON.PAID', type: 'badge' },
  ];

  private readonly memo = new Memo();

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  get paymentSelects(): FilterSelect[] {
    return this.memo.get('paymentSelects', [...languageOf(this.translate)], () => [{
      key: 'partyType', label: this.translate.instant('ERP.MON.PARTY'), all: this.translate.instant('ERP.ALL_PARTIES'),
      options: [{ value: 'CUSTOMER', label: this.translate.instant('ERP.SAL.CUSTOMER') },
        { value: 'SUPPLIER', label: this.translate.instant('ERP.COL.SUPPLIER') }],
    }, {
      key: 'method', label: this.translate.instant('ERP.SAL.METHOD'), all: this.translate.instant('ERP.ALL_METHODS'),
      options: [{ value: 'CASH', label: this.translate.instant('ERP.SAL.CASH') }, { value: 'UPI', label: 'UPI' },
        { value: 'CARD', label: this.translate.instant('ERP.SAL.CARD') },
        { value: 'BANK_TRANSFER', label: this.translate.instant('ERP.MON.BANK_TRANSFER') },
        { value: 'CHEQUE', label: this.translate.instant('ERP.MON.CHEQUE') }],
    }]);
  }

  get expenseSelects(): FilterSelect[] {
    return this.memo.get('expenseSelects', [...languageOf(this.translate), this.categories], () => [{
      key: 'categoryId', label: this.translate.instant('ERP.MON.CATEGORY'),
      all: this.translate.instant('ERP.ALL_CATEGORIES'),
      options: asList(this.categories).map((c: any) => ({ value: String(c.id), label: c.name })),
    }]);
  }

  ngOnDestroy() {
    [this.paymentList, this.transferList, this.expenseList].forEach(l => l.close());
  }

  ngOnInit() {
    this.canManage = this.erp.can('payments.manage');
    this.canExpense = this.erp.can('expenses.manage');
    this.loadAccounts();
    this.erp.get('/sales/customers').subscribe(c => this.customers = asList(c).filter(x => !x.walkIn), () => this.customers = []);
    this.erp.get('/purchasing/suppliers').subscribe(s => this.suppliers = asList(s), () => this.suppliers = []);
    this.erp.get('/expenses/categories').subscribe(c => this.categories = asList(c), () => this.categories = []);
    if (this.canExpense && this.erp.hasFeature('accounting') && this.erp.can('accounting.view')) {
      this.erp.getQuietly('/accounting/accounts').subscribe(a => this.chart = asList(a), () => { });
    }
    this.load();
  }

  show(tab: MoneyTab) {
    this.tab = tab;
    this.load();
  }

  load() {
    const done = () => this.loading = false;
    this.loading = true;
    if (this.tab === 'payments') {
      this.paymentList.load();
      done();
    } else if (this.tab === 'cash') {
      this.erp.get('/payments/cash-book').subscribe(c => {
 this.cashBook = c; done();
}, done);
      this.transferList.load();
    } else if (this.tab === 'expenses') {
      this.expenseList.load();
      done();
    } else {
      // who owes what reads its own two lists
      done();
    }
  }

  loadAccounts() {
    this.erp.get('/payments/accounts').subscribe(a => this.accounts = asList(a));
  }

  // payments

  partiesFor(type: string): any[] {
    return type === 'SUPPLIER' ? this.suppliers : this.customers;
  }

  partyChanged() {
    this.openDocs = [];
    this.allocate = {};
    if (!this.payment.partyId) {
      return;
    }
    this.erp.get('/payments/open', { partyType: this.payment.partyType, partyId: this.payment.partyId })
      .subscribe(d => this.openDocs = asList(d));
  }

  get allocatedTotal(): number {
    return Object.values(this.allocate).reduce((s: number, v: any) => s + (+v || 0), 0);
  }

  record() {
    const allocations = Object.keys(this.allocate).filter(k => this.allocate[k] > 0)
      .map(k => ({ documentId: +k, amount: this.allocate[k] }));
    const body = { ...this.payment, allocations,
      direction: this.payment.direction, idempotencyKey: this.payment.idempotencyKey };
    this.erp.post('/payments', body).subscribe(p => {
      this.toastr.success(this.translate.instant('ERP.MON.RECORDED', { number: p.number }));
      this.payment = this.emptyPayment();
      this.openDocs = [];
      this.allocate = {};
      this.load();
    }, e => this.error(e));
  }

  onPaymentAction(e: { action: string; row: any }) {
    const reason = window.prompt(this.translate.instant('ERP.MON.REVERSE_WHY'));
    if (!reason) {
      return;
    }
    this.erp.post(`/payments/${e.row.id}/reverse`, { reason }).subscribe(() => this.load(), err => this.error(err));
  }

  // cash and bank

  addAccount() {
    this.erp.post('/payments/accounts', this.newAccount).subscribe(() => {
      this.newAccount = { name: '', kind: 'BANK', bankName: '', accountLast4: '', openingBalance: 0 };
      this.loadAccounts();
      this.load();
      this.toastr.success(this.translate.instant('ERP.SAVED'));
    }, e => this.error(e));
  }

  move() {
    this.erp.post('/payments/transfers', this.transfer).subscribe(() => {
      this.transfer = { fromAccountId: null, toAccountId: null, amount: null, charges: 0, reference: '' };
      this.toastr.success(this.translate.instant('ERP.SAVED'));
      this.load();
    }, e => this.error(e));
  }

  isSettlement(): boolean {
    const from = this.accounts.find(a => a.id === this.transfer.fromAccountId);
    return from?.kind === 'UPI_SETTLEMENT';
  }

  // expenses

  /** The new category is chosen in the expense being entered; the rest of it stays. */
  categoryAdded(category: any) {
    this.categories = [...this.categories, category].sort((a, b) => a.name.localeCompare(b.name));
    // once the box has drawn the new choice; before that it would stay blank
    setTimeout(() => this.expense.categoryId = category.id);
    this.addingCategory = false;
    this.toastr.success(this.translate.instant('ERP.MON.CATEGORY_ADDED', { name: category.name }));
  }

  addExpense() {
    this.erp.post('/expenses', this.expense).subscribe(x => {
      this.toastr.success(this.translate.instant('ERP.MON.RECORDED', { number: x.number }));
      this.expense = this.emptyExpense();
      this.load();
    }, e => this.error(e));
  }

  // helpers

  accountName(id: number): string {
    return this.accounts.find(a => a.id === id)?.name || String(id);
  }

  private withParty(p: any) {
    const list = this.partiesFor(p.partyType);
    return { ...p, partyName: list.find(x => x.id === p.partyId)?.name || `#${p.partyId}` };
  }

  private expenseRow(x: any) {
    return { ...x, categoryName: this.categories.find(c => c.id === x.categoryId)?.name,
      gst: (+x.cgst) + (+x.sgst) + (+x.igst),
      paidState: x.status !== 'POSTED' ? x.status : x.paidFromAccountId ? 'PAID' : 'OWED' };
  }

  private emptyPayment() {
    return { direction: 'IN', partyType: 'CUSTOMER', partyId: null, cashBankAccountId: null, method: 'CASH',
      amount: null, reference: '', notes: '', idempotencyKey: 'ui-' + Date.now() + '-' + Math.random().toString(36).slice(2) };
  }

  private emptyExpense() {
    return { categoryId: null, payee: '', description: '', taxableAmount: null, gstRate: 0, supplierGstin: '',
      paidFromAccountId: null, expenseDate: localDay() };
  }

  private error(e: any) {
    this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED'));
  }
}
