import { Component, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn } from '../shared/erp-table.component';

/** GST registration, dated rates and a tax preview (plan V4.1 to V4.3). Nothing is filed from here (D17). */
@Component({
  selector: 'ngx-erp-gst',
  templateUrl: './erp-gst.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpGstComponent implements OnInit {
  registration: any = null;
  rates: any[] = [];
  loading = true;
  canManage = false;
  rate = { hsnCode: '', rate: 5, cessRate: 0, category: 'TAXABLE', effectiveFrom: new Date().toISOString().substring(0, 10), note: '' };
  preview = { hsnCode: '', rate: null, amount: 112, inclusive: true, otherState: '', sale: true };
  result: any = null;
  categories = ['TAXABLE', 'NIL', 'EXEMPT'];

  rateColumns: ErpColumn[] = [
    { key: 'hsnCode', title: 'ERP.COL.HSN' },
    { key: 'rate', title: 'ERP.COL.GST_RATE', type: 'number' },
    { key: 'cessRate', title: 'ERP.COL.CESS_RATE', type: 'number' },
    { key: 'category', title: 'ERP.COL.CATEGORY', type: 'badge' },
    { key: 'effectiveFrom', title: 'ERP.COL.FROM', type: 'date' },
    { key: 'effectiveTo', title: 'ERP.COL.TO', type: 'date' },
    { key: 'note', title: 'ERP.COL.NOTE' },
  ];
  branchColumns: ErpColumn[] = [
    { key: 'code', title: 'ERP.COL.CODE' },
    { key: 'name', title: 'ERP.COL.NAME' },
    { key: 'stateCode', title: 'ERP.COL.STATE' },
  ];

  returns: any = null;
  retFrom = new Date(new Date().getFullYear(), new Date().getMonth(), 1).toISOString().substring(0, 10);
  retTo = new Date().toISOString().substring(0, 10);
  sections = ['b2b', 'b2cl', 'b2cs', 'cdnr', 'cdnur', 'hsn', 'inward', 'debit-notes', 'expenses', 'supplier-credits'];

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  ngOnInit() {
    this.canManage = this.erp.can('gst.manage');
    this.erp.get('/gst/registration').subscribe(r => this.registration = r);
    this.load();
  }

  load() {
    this.loading = true;
    this.erp.get('/gst/rates').subscribe(r => {
 this.rates = r; this.loading = false;
}, () => this.loading = false);
  }

  seed() {
    this.erp.post('/gst/rates/seed', {}).subscribe((r: any) => {
      this.toastr.success(this.translate.instant('ERP.GST.SEEDED', { count: r.added }));
      this.load();
    }, e => this.error(e));
  }

  addRate() {
    this.erp.post('/gst/rates', this.rate).subscribe(() => {
      this.toastr.success(this.translate.instant('ERP.SAVED'));
      this.load();
    }, e => this.error(e));
  }

  calculate() {
    const body = { ...this.preview, otherState: this.preview.otherState || null };
    this.erp.post('/gst/calculate', body).subscribe(r => this.result = r, e => this.error(e));
  }

  private error(e: any) {
    this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED'));
  }

  loadReturns() {
    this.erp.get('/gst/returns', { from: this.retFrom, to: this.retTo }).subscribe(r => this.returns = r,
      e => this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED')));
  }

  download(format: string, section?: string) {
    const params: any = { from: this.retFrom, to: this.retTo, format };
    if (section) {
      params.section = section;
    }
    this.erp.blob('/gst/returns/export', params).subscribe(b => {
      const a = document.createElement('a');
      a.href = URL.createObjectURL(b);
      a.download = `gst-${this.retFrom}-to-${this.retTo}${section ? '-' + section + '.csv' : '.json'}`;
      a.click();
    });
  }
}
