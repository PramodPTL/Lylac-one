import { Component, OnInit } from '@angular/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn } from '../shared/erp-table.component';

/** Append-only audit trail and background jobs of the business (plan V1.7, V1.9). */
@Component({
  selector: 'ngx-erp-audit',
  templateUrl: './erp-audit.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpAuditComponent implements OnInit {
  events: any[] = [];
  jobs: any[] = [];
  loading = true;
  page = 0;

  columns: ErpColumn[] = [
    { key: 'occurredAt', title: 'ERP.COL.WHEN', type: 'datetime' },
    { key: 'actor', title: 'ERP.COL.USER' },
    { key: 'action', title: 'ERP.COL.ACTION', type: 'badge' },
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

  constructor(private erp: ErpService) { }

  ngOnInit() {
    this.load();
    this.erp.get('/jobs').subscribe(j => this.jobs = j);
  }

  load() {
    this.loading = true;
    this.erp.get('/audit', { page: this.page, size: 50 }).subscribe(e => {
 this.events = e; this.loading = false;
});
  }

  next(delta: number) {
    this.page = Math.max(0, this.page + delta);
    this.load();
  }
}
