import { Component, OnDestroy, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { Subscription } from 'rxjs';
import { map } from 'rxjs/operators';

import { ErpService } from '../services/erp.service';
import { FilterDate, FilterSelect } from '../../shared/ui/filter-bar/filter-bar.component';
import { AddressList } from '../../shared/utils/address-list';
import { asList } from '../../shared/utils/as-list';
import { languageOf, Memo } from '../../shared/utils/memo';
import { PagedList } from '../../shared/utils/paged-list';
import { ErpColumn } from '../shared/erp-table.component';

/** The API's modules of the audit trail, in the order of the menu, under the menu's own names. */
export const AUDIT_MODULES: Record<string, string> = Object.fromEntries([
  ...['PRODUCTS', 'INVENTORY', 'SALES', 'PURCHASING', 'MONEY', 'ACCOUNTING', 'GST', 'REPORTS', 'DOCUMENTS', 'IMPORTS',
    'EMPLOYEES', 'SETTINGS'].map(m => [m, 'ERP.NAV.' + m]),
  ['OTHER', 'ERP.AUD.OTHER'],
]);

/**
 * Append-only audit trail and background jobs of the business (plan V1.7, V1.9). The place in the trail is
 * in the address (ADR 0052).
 */
@Component({
  selector: 'ngx-erp-audit',
  templateUrl: './erp-audit.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpAuditComponent implements OnInit, OnDestroy {
  readonly events = new AddressList(p => this.erp.getPage('/audit', p).pipe(
    map(page => ({ ...page, items: page.items.map(e => ({ ...e, moduleName: this.moduleName(e.module) })) }))),
  this.router, this.route, {
    sort: 'date', direction: 'desc', sorts: ['date', 'user', 'action', 'module'],
    filters: ['q', 'from', 'to', 'user', 'action', 'module'],
  });
  readonly jobs = new PagedList(p => this.erp.getPage('/jobs', p), { size: 20 });
  /** The people and actions that have a record. */
  choices: { users: string[]; actions: string[] } = { users: [], actions: [] };

  columns: ErpColumn[] = [
    { key: 'occurredAt', title: 'ERP.COL.WHEN', type: 'datetime', sort: 'date' },
    { key: 'actor', title: 'ERP.COL.USER', sort: 'user' },
    { key: 'action', title: 'ERP.COL.ACTION', type: 'badge', sort: 'action' },
    { key: 'moduleName', title: 'ERP.COL.MODULE', sort: 'module' },
    { key: 'entityType', title: 'ERP.COL.RECORD' },
    { key: 'entityId', title: 'ERP.COL.ID' },
    { key: 'ipAddress', title: 'ERP.COL.IP' },
  ];
  jobColumns: ErpColumn[] = [
    { key: 'createdAt', title: 'ERP.COL.WHEN', type: 'datetime' },
    { key: 'type', title: 'ERP.COL.TYPE' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
    { key: 'attempts', title: 'ERP.COL.ATTEMPTS', type: 'number' },
    { key: 'result', title: 'ERP.COL.RESULT' },
  ];

  private readonly memo = new Memo();
  private readonly subs = new Subscription();

  constructor(private erp: ErpService, private router: Router, private route: ActivatedRoute,
              private translate: TranslateService) { }

  get selects(): FilterSelect[] {
    return this.memo.get('selects', [...languageOf(this.translate), this.choices], () => [
      { key: 'user', label: this.translate.instant('ERP.COL.USER'), all: this.translate.instant('ERP.AUD.ALL_USERS'),
        options: this.choices.users.map(u => ({ value: u, label: u })) },
      { key: 'action', label: this.translate.instant('ERP.COL.ACTION'),
        all: this.translate.instant('ERP.AUD.ALL_ACTIONS'),
        options: this.choices.actions.map(a => ({ value: a, label: a })) },
      { key: 'module', label: this.translate.instant('ERP.COL.MODULE'),
        all: this.translate.instant('ERP.AUD.ALL_MODULES'),
        options: Object.keys(AUDIT_MODULES).map(m => ({ value: m, label: this.moduleName(m) })) },
    ]);
  }

  get dates(): FilterDate[] {
    return this.memo.get('dates', [...languageOf(this.translate)], () => [
      { key: 'from', label: this.translate.instant('UI.DATE_FROM') },
      { key: 'to', label: this.translate.instant('UI.DATE_TO') },
    ]);
  }

  ngOnInit() {
    this.subs.add(this.route.queryParamMap.subscribe(address => this.events.read(address)));
    // the module names are put in when the page is read
    this.subs.add(this.translate.onLangChange.subscribe(() => this.events.load()));
    this.erp.getQuietly('/audit/choices')
      .subscribe(c => this.choices = { users: asList(c.users), actions: asList(c.actions) }, () => { });
    this.jobs.load();
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
    this.events.close();
    this.jobs.close();
  }

  private moduleName(module: string): string {
    return this.translate.instant(AUDIT_MODULES[module] ?? AUDIT_MODULES.OTHER);
  }
}
