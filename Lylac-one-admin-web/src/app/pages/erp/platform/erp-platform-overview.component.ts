import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';
import { asList } from '../../shared/utils/as-list';

const QUIET_DAYS = 7;
const DAY_MS = 24 * 60 * 60 * 1000;

/** The platform at a glance: orders today, drug licences to act on and pharmacies that have gone quiet. */
@Component({
  selector: 'ngx-erp-platform-overview',
  templateUrl: './erp-platform-overview.component.html',
  styleUrls: ['../erp.component.scss', '../erp-page.scss', './erp-platform-overview.component.scss'],
  standalone: false,
})
export class ErpPlatformOverviewComponent implements OnInit {
  readonly quietDays = QUIET_DAYS;
  loading = true;
  failed = false;
  ordersToday = 0;
  alertDays = 0;
  pharmacies: any[] = [];
  open = 0;
  erpActive = 0;
  licences: any[] = [];
  quiet: any[] = [];

  licenceColumns: ErpColumn[] = [
    { key: 'store_name', title: 'ERP.OVERVIEW.STORE' },
    { key: 'business_name', title: 'ERP.OVERVIEW.BUSINESS' },
    { key: 'drug_license_number', title: 'ERP.OVERVIEW.LICENCE' },
    { key: 'license_expiry_date', title: 'ERP.OVERVIEW.EXPIRY', type: 'date' },
    { key: 'state', title: 'ERP.OVERVIEW.STATE' },
  ];
  quietColumns: ErpColumn[] = [
    { key: 'store_name', title: 'ERP.OVERVIEW.BUSINESS' },
    { key: 'lastSignIn', title: 'ERP.OVERVIEW.LAST_SIGN_IN', type: 'datetime' },
  ];
  actions: ErpRowAction[] = [{ id: 'open', label: 'ERP.OVERVIEW.OPEN_STORE' }];

  constructor(private erp: ErpService, private router: Router, private translate: TranslateService) { }

  ngOnInit() {
    this.erp.get('/platform/reports/overview').subscribe({
      next: o => {
        this.show(o);
        this.loading = false;
      },
      error: () => {
        this.loading = false;
        this.failed = true;
      },
    });
  }

  openStore(row: any) {
    this.router.navigate(['/pages/store-management/store', row.store_code]);
  }

  private show(o: any) {
    const stores = asList(o.stores);
    this.ordersToday = o.ordersToday;
    this.alertDays = o.licenseAlertDays;
    this.pharmacies = stores.filter(s => !s.branch);
    this.open = this.pharmacies.filter(s => s.open_for_orders).length;
    this.erpActive = this.pharmacies.filter(s => s.erp_active).length;
    // the server sorts by expiry date, so the longest expired comes first and the missing ones last
    this.licences = stores.filter(s => s.license_state !== 'VALID').map(s => ({
      ...s,
      state: this.translate.instant(`ERP.OVERVIEW.${s.license_state}`, { days: s.license_days_left }),
    }));
    const since = Date.now() - QUIET_DAYS * DAY_MS;
    this.quiet = this.pharmacies
      .filter(s => !s.last_sign_in || Date.parse(s.last_sign_in) <= since)
      .map(s => ({ ...s, lastSignIn: s.last_sign_in || this.translate.instant('ERP.OVERVIEW.NEVER') }));
  }
}
