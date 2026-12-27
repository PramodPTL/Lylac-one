import { Component, OnInit } from '@angular/core';

import { ErpService } from '../services/erp.service';
import { PagedList } from '../../shared/utils/paged-list';
import { ErpColumn } from '../shared/erp-table.component';

/** Append-only audit trail and background jobs of the business (plan V1.7, V1.9). */
@Component({
  selector: 'ngx-erp-audit',
  templateUrl: './erp-audit.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpAuditComponent implements OnInit {
  /** The business's audit events and jobs, paged by the API with their totals (ADR 0050). */
  readonly events = new PagedList(p => this.erp.getPage('/audit', p), { size: 50 });
  readonly jobs = new PagedList(p => this.erp.getPage('/jobs', p), { size: 20 });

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
    this.events.load();
    this.jobs.load();
  }
}
