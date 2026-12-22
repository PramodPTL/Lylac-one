import { Component, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';

/** Data import: check a CSV file, read its errors, then bring it in (plan V9.5). */
@Component({
  selector: 'ngx-erp-imports',
  templateUrl: './erp-imports.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpImportsComponent implements OnInit {
  kinds = ['PRODUCTS', 'OPENING_STOCK', 'CUSTOMERS', 'SUPPLIERS', 'OPENING_BALANCES'];
  kind = 'PRODUCTS';
  fileName = '';
  content = '';
  result: any = null;
  history: any[] = [];
  loading = true;

  columns: ErpColumn[] = [
    { key: 'createdAt', title: 'ERP.COL.WHEN', type: 'datetime' },
    { key: 'kind', title: 'ERP.COL.TYPE', type: 'badge' },
    { key: 'fileName', title: 'ERP.COL.FILE' },
    { key: 'rowCount', title: 'ERP.IMP.ROWS', type: 'number' },
    { key: 'errorCount', title: 'ERP.IMP.ERRORS', type: 'number' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
    { key: 'result', title: 'ERP.IMP.RESULT' },
  ];
  actions: ErpRowAction[] = [
    { id: 'open', label: 'ERP.DOC.DETAILS' },
    { id: 'errors', label: 'ERP.IMP.ERROR_REPORT', when: r => r.errorCount > 0 },
  ];
  errorColumns: ErpColumn[] = [
    { key: 'row', title: 'ERP.IMP.ROW', type: 'number' },
    { key: 'column', title: 'ERP.IMP.COLUMN' },
    { key: 'message', title: 'ERP.IMP.PROBLEM' },
  ];

  constructor(private erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  ngOnInit() {
    this.load();
  }

  load() {
    this.loading = true;
    this.erp.get('/imports').subscribe(h => {
      this.history = h;
      this.loading = false;
    }, () => this.loading = false);
  }

  template() {
    this.erp.blob(`/imports/templates/${this.kind}`).subscribe(b => this.erp.open(b, this.kind.toLowerCase() + '-template.csv'));
  }

  pick(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files && input.files[0];
    if (!file) {
      return;
    }
    this.fileName = file.name;
    const reader = new FileReader();
    reader.onload = () => this.content = String(reader.result);
    reader.readAsText(file);
  }

  check() {
    this.erp.post('/imports', { kind: this.kind, fileName: this.fileName, content: this.content }).subscribe(r => {
      this.result = r;
      this.load();
    });
  }

  commit() {
    this.erp.post(`/imports/${this.result.id}/commit`, {}).subscribe(r => {
      this.result = { ...this.result, ...r, errors: [] };
      this.toastr.success(r.result);
      this.load();
    });
  }

  onAction(e: { action: string; row: any }) {
    if (e.action === 'errors') {
      this.erp.blob(`/imports/${e.row.id}/errors.csv`).subscribe(b => this.erp.open(b, `import-${e.row.id}-errors.csv`));
    } else {
      this.erp.get(`/imports/${e.row.id}`).subscribe(r => this.result = r);
    }
  }
}
