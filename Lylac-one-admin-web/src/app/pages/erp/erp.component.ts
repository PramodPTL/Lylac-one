import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';

import { ErpContext, ErpService } from './services/erp.service';

interface ErpNavItem {
  link: string;
  title: string;
  feature?: string;
  permission?: string;
}

/** ERP workspace shell (plan V1.11): branch switcher and navigation built from permissions and plan features. */
@Component({
  selector: 'ngx-erp',
  templateUrl: './erp.component.html',
  styleUrls: ['./erp.component.scss'],
  standalone: false,
})
export class ErpComponent implements OnInit {
  context: ErpContext;
  loading = true;
  failed = false;

  readonly nav: ErpNavItem[] = [
    { link: 'dashboard', title: 'ERP.NAV.DASHBOARD' },
    { link: 'settings', title: 'ERP.NAV.SETTINGS' },
    { link: 'products', title: 'ERP.NAV.PRODUCTS', feature: 'inventory', permission: 'inventory.view' },
    { link: 'inventory', title: 'ERP.NAV.INVENTORY', feature: 'inventory', permission: 'inventory.view' },
    { link: 'counts', title: 'ERP.NAV.COUNTS', feature: 'inventory', permission: 'inventory.count' },
    { link: 'sales', title: 'ERP.NAV.SALES', feature: 'sales', permission: 'sales.view' },
    { link: 'purchasing', title: 'ERP.NAV.PURCHASING', feature: 'purchasing', permission: 'purchasing.view' },
    { link: 'money', title: 'ERP.NAV.MONEY', feature: 'payments', permission: 'payments.view' },
    { link: 'accounting', title: 'ERP.NAV.ACCOUNTING', feature: 'accounting', permission: 'accounting.view' },
    { link: 'gst', title: 'ERP.NAV.GST', feature: 'gst', permission: 'gst.view' },
    { link: 'reports', title: 'ERP.NAV.REPORTS', feature: 'reports', permission: 'reports.view' },
    { link: 'documents', title: 'ERP.NAV.DOCUMENTS', feature: 'documents', permission: 'documents.view' },
    { link: 'imports', title: 'ERP.NAV.IMPORTS', feature: 'import', permission: 'import.manage' },
    { link: 'employees', title: 'ERP.NAV.EMPLOYEES', feature: 'employees', permission: 'employees.manage' },
    { link: 'audit', title: 'ERP.NAV.AUDIT', permission: 'audit.view' },
  ];

  constructor(public erp: ErpService, private router: Router) { }

  ngOnInit() {
    this.reload();
  }

  reload() {
    this.loading = true;
    this.erp.loadContext().subscribe({
      next: c => { this.context = c; this.loading = false; this.failed = false; },
      error: () => { this.loading = false; this.failed = true; },
    });
  }

  visible(item: ErpNavItem): boolean {
    if (!this.context || !this.context.activated) {
      return item.link === 'dashboard';
    }
    return (!item.feature || this.erp.hasFeature(item.feature))
      && (!item.permission || this.erp.can(item.permission));
  }

  /** On a phone the sections scroll sideways; keep the open one in view. */
  scrollIntoView(bar: HTMLElement) {
    setTimeout(() => {
      const active = bar?.querySelector('a.active') as HTMLElement;
      if (active && bar.scrollWidth > bar.clientWidth) {
        bar.scrollTo({ left: active.offsetLeft - bar.offsetLeft - 12, behavior: 'smooth' });
      }
    });
  }

  changeBranch(branchId: number) {
    this.erp.selectBranch(branchId);
    this.reload();
    this.router.navigate(['/pages/erp/dashboard']);
  }
}
