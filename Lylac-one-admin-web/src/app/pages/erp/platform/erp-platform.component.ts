import { Component, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn } from '../shared/erp-table.component';
import { PagedList } from '../../shared/utils/paged-list';
import { asList } from '../../shared/utils/as-list';

/** Lylac-One's own books, platform permissions, pharmacies on the ERP and support access (plan V11.1, V11.3). */
@Component({
  selector: 'ngx-erp-platform',
  templateUrl: './erp-platform.component.html',
  // the shell's stylesheet keeps the title in the header row
  styleUrls: ['../erp.component.scss', '../erp-page.scss'],
  standalone: false,
})
export class ErpPlatformComponent implements OnInit {
  me: any = null;
  failed = false;
  accounts: any[] = [];
  trialBalance: any = null;
  journals: any[] = [];
  /** Every pharmacy business on the platform, searched and paged by the API (ADR 0050). */
  readonly businessList = new PagedList(p => this.erp.getPage('/platform/reports/businesses', p), { size: 50 });
  grants: any[] = [];
  users: any[] = [];
  entry: any = { narration: '', debitAccount: null, creditAccount: null, amount: null };

  tbColumns: ErpColumn[] = [
    { key: 'code', title: 'ERP.COL.CODE' },
    { key: 'name', title: 'ERP.COL.NAME' },
    { key: 'debit', title: 'ERP.COL.DEBIT', type: 'money' },
    { key: 'credit', title: 'ERP.COL.CREDIT', type: 'money' },
  ];
  journalColumns: ErpColumn[] = [
    { key: 'date', title: 'ERP.COL.DATE', type: 'date' },
    { key: 'number', title: 'ERP.COL.NUMBER' },
    { key: 'narration', title: 'ERP.COL.NARRATION' },
    { key: 'total', title: 'ERP.COL.AMOUNT', type: 'money' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
  ];
  businessColumns: ErpColumn[] = [
    { key: 'business_id', title: 'ERP.PLAT.ID' },
    { key: 'legal_name', title: 'ERP.COL.NAME' },
    { key: 'gst_scheme', title: 'ERP.PLAT.SCHEME' },
    { key: 'branches', title: 'ERP.BRANCHES', type: 'number' },
    { key: 'activated_at', title: 'ERP.PLAT.ACTIVATED', type: 'datetime' },
    { key: 'support_open', title: 'ERP.PLAT.SUPPORT_OPEN', type: 'bool' },
  ];
  grantColumns: ErpColumn[] = [
    { key: 'businessId', title: 'ERP.PLAT.ID' },
    { key: 'reason', title: 'ERP.PLAT.REASON' },
    { key: 'grantedBy', title: 'ERP.PLAT.GRANTED_BY' },
    { key: 'expiresAt', title: 'ERP.PLAT.EXPIRES', type: 'datetime' },
  ];
  userColumns: ErpColumn[] = [
    { key: 'userName', title: 'ERP.COL.USER' },
    { key: 'firstAdmin', title: 'ERP.PLAT.FIRST_ADMIN', type: 'bool' },
    { key: 'perms', title: 'ERP.COL.PERMISSIONS' },
  ];

  constructor(private erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  has(p: string): boolean {
    return !!this.me && asList(this.me.permissions).includes(p);
  }

  ngOnInit() {
    this.erp.get('/platform/me').subscribe({ next: me => {
 this.me = me; this.load();
}, error: () => this.failed = true });
  }

  load() {
    if (this.has('platform.books.view')) {
      this.erp.get('/platform/books/accounts').subscribe(a => this.accounts = asList(a).filter(x => !x.group));
      this.erp.get('/platform/books/trial-balance').subscribe(t => this.trialBalance = t);
      this.erp.get('/platform/books/journals').subscribe(j => this.journals = j);
    }
    if (this.has('platform.reports.view')) {
      this.businessList.load();
    }
    if (this.has('platform.support.read')) {
      this.erp.get('/platform/support/grants').subscribe(g => this.grants = g);
    }
    if (this.has('platform.permissions.manage')) {
      this.erp.get('/platform/users').subscribe(u => this.users = asList(u).map(x => ({ ...x, perms: asList(x.permissions).join(', ') })));
    }
  }

  postEntry() {
    const e = this.entry;
    this.erp.post('/platform/books/journals', {
      narration: e.narration,
      lines: [
        { accountId: e.debitAccount, debit: e.amount, credit: 0 },
        { accountId: e.creditAccount, debit: 0, credit: e.amount },
      ],
    }).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.SAVED'));
      this.entry = { narration: '', debitAccount: null, creditAccount: null, amount: null };
      this.load();
    });
  }
}
