import { Component, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpContext, ErpService } from '../services/erp.service';
import { ErpColumn } from '../shared/erp-table.component';

/** ERP home: activation for a new business, then branches and today's figures (plan V1.11, V10.4). */
@Component({
  selector: 'ngx-erp-dashboard',
  templateUrl: './erp-dashboard.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpDashboardComponent implements OnInit {
  context: ErpContext;
  dashboard: any;
  activating = false;

  branchColumns: ErpColumn[] = [
    { key: 'code', title: 'ERP.COL.CODE' },
    { key: 'name', title: 'ERP.COL.NAME' },
    { key: 'head', title: 'ERP.COL.HEAD_BRANCH', type: 'bool' },
    { key: 'stateCode', title: 'ERP.COL.STATE' },
    { key: 'reservationTimeoutHours', title: 'ERP.COL.RESERVATION_HOURS', type: 'number' },
  ];

  constructor(private erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  ngOnInit() {
    this.erp.context$.subscribe(c => {
      this.context = c;
      if (c && c.activated && this.erp.can('dashboard.view')) {
        this.erp.get('/dashboard').subscribe({ next: d => this.dashboard = d, error: () => this.dashboard = null });
      }
    });
  }

  activate() {
    this.activating = true;
    this.erp.activate().subscribe({
      next: () => {
        this.activating = false;
        this.toastr.success(this.translate.instant('ERP.ACTIVATED'));
        this.erp.loadContext().subscribe();
      },
      error: () => this.activating = false,
    });
  }
}
