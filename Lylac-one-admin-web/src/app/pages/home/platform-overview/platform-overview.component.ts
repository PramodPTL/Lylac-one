import { Component, OnDestroy, OnInit } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';
import { Subscription } from 'rxjs';

import { ErpService } from '../../erp/services/erp.service';
import { DataColumn } from '../../shared/ui/data-table/data-table.component';
import { Tone } from '../../shared/ui/status-badge/status-badge.component';
import { asList } from '../../shared/utils/as-list';

const QUIET_DAYS = 7;
const DAY_MS = 24 * 60 * 60 * 1000;

/** The platform admin's start page: orders today, drug licences to act on and pharmacies gone quiet. */
@Component({
  selector: 'ngx-platform-overview',
  templateUrl: './platform-overview.component.html',
  styleUrls: ['./platform-overview.component.scss'],
  standalone: false,
})
export class PlatformOverviewComponent implements OnInit, OnDestroy {
  readonly quietDays = QUIET_DAYS;
  readonly licenceColumns: DataColumn[] = [
    { key: 'store_name', title: 'ERP.OVERVIEW.STORE' },
    { key: 'business_name', title: 'ERP.OVERVIEW.BUSINESS' },
    { key: 'drug_license_number', title: 'ERP.OVERVIEW.LICENCE' },
    { key: 'license_expiry_date', title: 'ERP.OVERVIEW.EXPIRY', type: 'date' },
    { key: 'license_state', title: 'ERP.OVERVIEW.STATE' },
  ];
  readonly quietColumns: DataColumn[] = [
    { key: 'store_name', title: 'ERP.OVERVIEW.BUSINESS' },
    { key: 'lastSignIn', title: 'ERP.OVERVIEW.LAST_SIGN_IN', type: 'datetime' },
  ];

  loading = true;
  failed = false;
  /** Null until the figures are in. */
  ordersToday: number | null = null;
  alertDays = 0;
  pharmacies: any[] | null = null;
  open: number | null = null;
  erpActive: number | null = null;
  licences: any[] = [];
  quiet: any[] = [];

  private sub: Subscription;

  constructor(private erp: ErpService, private translate: TranslateService) { }

  ngOnInit() {
    this.load();
  }

  ngOnDestroy() {
    this.sub?.unsubscribe();
  }

  load() {
    this.loading = true;
    this.failed = false;
    this.sub = this.erp.get('/platform/reports/overview').subscribe({
      next: answer => {
        this.show(answer);
        this.loading = false;
      },
      error: () => {
        this.loading = false;
        this.failed = true;
      },
    });
  }

  rowLink = (store: any) => ['/pages/store-management/store', store.store_code];

  tone(state: string): Tone {
    return state === 'EXPIRED' ? 'danger' : 'pending';
  }

  private show(answer: any) {
    const stores = asList<any>(answer?.stores);
    this.ordersToday = answer?.ordersToday;
    this.alertDays = answer?.licenseAlertDays;
    this.pharmacies = stores.filter(store => !store.branch);
    this.open = this.pharmacies.filter(store => store.open_for_orders).length;
    this.erpActive = this.pharmacies.filter(store => store.erp_active).length;
    // the server sorts by expiry date, so the longest expired comes first and the missing ones last
    this.licences = stores.filter(store => store.license_state !== 'VALID');
    const since = Date.now() - QUIET_DAYS * DAY_MS;
    this.quiet = this.pharmacies
      .filter(store => !store.last_sign_in || Date.parse(store.last_sign_in) <= since)
      .map(store => ({
        ...store, lastSignIn: store.last_sign_in || this.translate.instant('ERP.OVERVIEW.NEVER'),
      }));
  }
}
