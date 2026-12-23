import { Component, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';
import { asList } from '../../shared/utils/as-list';

/** Operational reports, their checks against the books, and their files (plan V10.1, V10.2). */
@Component({
  selector: 'ngx-erp-reports',
  templateUrl: './erp-reports.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpReportsComponent implements OnInit {
  definitions: any[] = [];
  key: string = null;
  from = '';
  to = '';
  report: any = null;
  columns: ErpColumn[] = [];
  rows: any[] = [];
  loading = false;
  canExport = false;
  exports: any[] = [];

  exportColumns: ErpColumn[] = [
    { key: 'createdAt', title: 'ERP.COL.WHEN', type: 'datetime' },
    { key: 'reportKey', title: 'ERP.REP.REPORT' },
    { key: 'format', title: 'ERP.COL.TYPE', type: 'badge' },
    { key: 'rowCount', title: 'ERP.IMP.ROWS', type: 'number' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
  ];
  exportActions: ErpRowAction[] = [{ id: 'download', label: 'ERP.DOC.DOWNLOAD', when: r => r.status === 'READY' }];

  constructor(private erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  ngOnInit() {
    this.canExport = this.erp.can('reports.export');
    this.erp.get('/reports').subscribe(d => {
      this.definitions = asList(d);
      if (this.definitions.length) {
        this.key = this.definitions[0].key;
        this.run();
      }
    });
    this.loadExports();
  }

  get dated(): boolean {
    return !!(this.definitions.find(d => d.key === this.key) || {}).dated;
  }

  private params(): any {
    const p: any = {};
    if (this.dated && this.from) {
 p.from = this.from;
}
    if (this.dated && this.to) {
 p.to = this.to;
}
    return p;
  }

  run() {
    this.loading = true;
    this.erp.get(`/reports/${this.key}`, this.params()).subscribe(r => {
      this.report = r;
      this.columns = asList(r?.columns).map(c => ({ key: c.key, title: c.label, type: c.type === 'number' ? 'number' : c.type }));
      const total: any = { ...r?.totals };
      if (r?.columns?.length) {
        total[r.columns[0].key] = this.translate.instant('ERP.REP.TOTAL');
      }
      this.rows = asList(r?.rows).length ? [...r.rows, total] : [];
      this.loading = false;
    }, () => this.loading = false);
  }

  download(format: string) {
    this.erp.blob(`/reports/${this.key}/export`, { ...this.params(), format })
      .subscribe(b => this.erp.open(b, `${this.key.toLowerCase()}.${format}`));
  }

  background(format: string) {
    this.erp.post('/reports/exports', { report: this.key, format, ...this.params() }).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.REP.QUEUED'));
      this.loadExports();
    });
  }

  loadExports() {
    if (this.erp.can('reports.export')) {
      this.erp.get('/reports/exports').subscribe(e => this.exports = e);
    }
  }

  onExportAction(e: { action: string; row: any }) {
    this.erp.blob(`/reports/exports/${e.row.id}/file`).subscribe(b => this.erp.open(b, e.row.fileName));
  }
}
