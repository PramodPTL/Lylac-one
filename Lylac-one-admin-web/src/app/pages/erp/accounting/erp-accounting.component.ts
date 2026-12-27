import { Component, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';
import { PagedList } from '../../shared/utils/paged-list';
import { asList } from '../../shared/utils/as-list';

type AccountingTab = 'trial' | 'pl' | 'bs' | 'journals' | 'ledger' | 'accounts' | 'periods';

/** The business's books (plan V3.8): trial balance, journals, ledger, chart of accounts and periods. */
@Component({
  selector: 'ngx-erp-accounting',
  templateUrl: './erp-accounting.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpAccountingComponent implements OnInit {
  tab: AccountingTab = 'trial';
  pl: any = null;
  bs: any = null;
  plFrom = new Date(new Date().getFullYear(), new Date().getMonth(), 1).toISOString().substring(0, 10);
  plTo = new Date().toISOString().substring(0, 10);
  loading = false;
  accounts: any[] = [];
  postable: any[] = [];
  groups: any[] = [];
  trial: any = null;
  /** Every branch's journal entries, paged, sorted and filtered by the API (ADR 0050). */
  readonly journalList = new PagedList(p => this.erp.getPage('/accounting/journals', p),
    { size: 50, filters: { allBranches: 'true' }, storageKey: 'erp.accounting.journals' });
  journal: any = null;
  ledger: any = null;
  ledgerAccount: number = null;
  periods: any[] = [];
  asOf = new Date().toISOString().substring(0, 10);
  manual = this.emptyManual();
  newAccount = { code: '', name: '', parentId: null };
  reverseReason = '';

  trialColumns: ErpColumn[] = [
    { key: 'code', title: 'ERP.COL.CODE' },
    { key: 'name', title: 'ERP.COL.ACCOUNT' },
    { key: 'type', title: 'ERP.COL.TYPE' },
    { key: 'balanceDebit', title: 'ERP.COL.DEBIT', type: 'money' },
    { key: 'balanceCredit', title: 'ERP.COL.CREDIT', type: 'money' },
  ];
  trialActions: ErpRowAction[] = [{ id: 'ledger', label: 'ERP.ACC.LEDGER' }];
  journalColumns: ErpColumn[] = [
    { key: 'date', title: 'ERP.COL.DATE', type: 'date', sort: 'date' },
    { key: 'number', title: 'ERP.COL.NUMBER', sort: 'number' },
    { key: 'sourceType', title: 'ERP.COL.SOURCE', type: 'badge' },
    { key: 'narration', title: 'ERP.COL.NARRATION' },
    { key: 'total', title: 'ERP.COL.AMOUNT', type: 'money', sort: 'total' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
  ];
  journalActions: ErpRowAction[] = [{ id: 'open', label: 'ERP.OPEN' }];
  lineColumns: ErpColumn[] = [
    { key: 'accountCode', title: 'ERP.COL.CODE' },
    { key: 'accountName', title: 'ERP.COL.ACCOUNT' },
    { key: 'description', title: 'ERP.COL.DESCRIPTION' },
    { key: 'debit', title: 'ERP.COL.DEBIT', type: 'money' },
    { key: 'credit', title: 'ERP.COL.CREDIT', type: 'money' },
  ];
  ledgerColumns: ErpColumn[] = [
    { key: 'date', title: 'ERP.COL.DATE', type: 'date' },
    { key: 'number', title: 'ERP.COL.NUMBER' },
    { key: 'narration', title: 'ERP.COL.NARRATION' },
    { key: 'debit', title: 'ERP.COL.DEBIT', type: 'money' },
    { key: 'credit', title: 'ERP.COL.CREDIT', type: 'money' },
    { key: 'balance', title: 'ERP.COL.BALANCE', type: 'money' },
  ];
  accountColumns: ErpColumn[] = [
    { key: 'code', title: 'ERP.COL.CODE' },
    { key: 'label', title: 'ERP.COL.ACCOUNT' },
    { key: 'type', title: 'ERP.COL.TYPE' },
    { key: 'controlRole', title: 'ERP.COL.KEPT_BY' },
    { key: 'active', title: 'ERP.COL.ACTIVE', type: 'bool' },
  ];
  periodColumns: ErpColumn[] = [
    { key: 'financialYear', title: 'ERP.COL.YEAR' },
    { key: 'startDate', title: 'ERP.COL.FROM', type: 'date' },
    { key: 'endDate', title: 'ERP.COL.TO', type: 'date' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
    { key: 'closedAt', title: 'ERP.COL.CLOSED', type: 'datetime' },
  ];
  periodActions: ErpRowAction[] = [
    { id: 'close', label: 'ERP.ACC.CLOSE', when: p => p.status === 'OPEN' && this.erp.can('accounting.periods') },
    { id: 'reopen', label: 'ERP.ACC.REOPEN', when: p => p.status === 'CLOSED' && this.erp.can('accounting.periods') },
  ];

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  ngOnInit() {
    this.erp.get('/accounting/accounts').subscribe(response => {
      const a = asList(response);
      this.accounts = a.map(x => ({ ...x, label: (x.group ? '' : '   ') + x.name }));
      this.postable = a.filter(x => !x.group && x.active && !x.controlRole);
      this.groups = a.filter(x => x.group);
    });
    this.load();
  }

  show(tab: AccountingTab) {
    this.tab = tab;
    this.journal = null;
    this.load();
  }

  load() {
    this.loading = true;
    const done = () => this.loading = false;
    switch (this.tab) {
      case 'trial':
        this.erp.get('/accounting/trial-balance', { asOf: this.asOf }).subscribe(t => {
 this.trial = t; done();
}, done);
        break;
      case 'pl':
        this.erp.get('/accounting/profit-and-loss', { from: this.plFrom, to: this.plTo })
          .subscribe(r => {
 this.pl = r; done();
}, done);
        break;
      case 'bs':
        this.erp.get('/accounting/balance-sheet', { asOf: this.asOf }).subscribe(r => {
 this.bs = r; done();
}, done);
        break;
      case 'journals':
        this.journalList.load();
        done();
        break;
      case 'ledger':
        if (this.ledgerAccount) {
          this.erp.get(`/accounting/ledger/${this.ledgerAccount}`).subscribe(l => {
 this.ledger = l; done();
}, done);
        } else {
          done();
        }
        break;
      case 'accounts':
        done();
        break;
      case 'periods':
        this.erp.get('/accounting/periods').subscribe(p => {
 this.periods = p; done();
}, done);
        break;
    }
  }

  onTrialAction(e: { action: string; row: any }) {
    this.ledgerAccount = e.row.accountId;
    this.show('ledger');
  }

  onJournalAction(e: { action: string; row: any }) {
    this.journal = e.row;
    this.reverseReason = '';
  }

  reverse() {
    this.erp.post(`/accounting/journals/${this.journal.id}/reverse`, { reason: this.reverseReason }).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.ACC.REVERSED'));
      this.journal = null;
      this.load();
    }, e => this.error(e));
  }

  onPeriodAction(e: { action: string; row: any }) {
    this.erp.post(`/accounting/periods/${e.row.id}/${e.action}`, {}).subscribe(() => this.load(), x => this.error(x));
  }

  addLine() {
    this.manual.lines.push({ accountId: null, debit: 0, credit: 0, description: '' });
  }

  removeLine(i: number) {
    this.manual.lines.splice(i, 1);
  }

  get manualDebit(): number {
    return this.manual.lines.reduce((s, l) => s + (+l.debit || 0), 0);
  }

  get manualCredit(): number {
    return this.manual.lines.reduce((s, l) => s + (+l.credit || 0), 0);
  }

  get manualBalanced(): boolean {
    return this.manualDebit > 0 && Math.abs(this.manualDebit - this.manualCredit) < 0.005 && !!this.manual.narration;
  }

  postManual() {
    this.erp.post('/accounting/journals', this.manual).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.ACC.POSTED'));
      this.manual = this.emptyManual();
      this.load();
    }, e => this.error(e));
  }

  addAccount() {
    this.erp.post('/accounting/accounts', this.newAccount).subscribe(() => {
      this.newAccount = { code: '', name: '', parentId: null };
      this.ngOnInit();
    }, e => this.error(e));
  }

  private emptyManual() {
    return { date: new Date().toISOString().substring(0, 10), narration: '', lines: [
      { accountId: null, debit: 0, credit: 0, description: '' },
      { accountId: null, debit: 0, credit: 0, description: '' },
    ] };
  }

  private error(e: any) {
    this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED'));
  }
}
