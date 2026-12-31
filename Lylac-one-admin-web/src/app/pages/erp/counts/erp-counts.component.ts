import { Component, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { PagedList } from '../../shared/utils/paged-list';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';
import { formatUnits } from '../shared/pack-units';

/** Physical stock counts (plan V2.10): count, enter quantities, post; large differences wait for a manager. */
@Component({
  selector: 'ngx-erp-counts',
  templateUrl: './erp-counts.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpCountsComponent implements OnInit {
  /** The branch's stock counts, newest first, paged by the API (ADR 0050). */
  readonly list = new PagedList(p => this.erp.getPage('/inventory/counts', p), { size: 20 });
  current: any = null;
  counted: { [lineId: number]: number } = {};
  reason = '';

  columns: ErpColumn[] = [
    { key: 'number', title: 'ERP.COL.NUMBER' },
    { key: 'createdAt', title: 'ERP.COL.WHEN', type: 'datetime' },
    { key: 'reason', title: 'ERP.COL.REASON' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
    { key: 'postedAt', title: 'ERP.COL.POSTED', type: 'datetime' },
  ];
  actions: ErpRowAction[] = [{ id: 'open', label: 'ERP.OPEN' }];

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  ngOnInit() {
    this.load();
  }

  load() {
    this.list.load();
  }

  start() {
    this.erp.post('/inventory/counts', { reason: this.reason }).subscribe(c => {
 this.reason = ''; this.open(c); this.load();
},
      e => this.error(e));
  }

  onAction(e: { action: string; row: any }) {
    this.erp.get(`/inventory/counts/${e.row.id}`).subscribe(c => this.open(c));
  }

  open(count: any) {
    this.current = count;
    this.counted = {};
    for (const l of count.lines) {
      this.counted[l.id] = l.countedQuantity == null ? l.systemQuantity : l.countedQuantity;
    }
  }

  get editable(): boolean {
    return this.current && (this.current.status === 'DRAFT' || this.current.status === 'PENDING_APPROVAL');
  }

  /** A quantity of a count line's product with its unit, such as 8 STRIP + 7 TABLET (103). */
  units(quantity: number, line: any): string {
    return formatUnits(quantity, line.baseUnit, line.packs);
  }

  save(then?: () => void) {
    this.erp.put(`/inventory/counts/${this.current.id}/lines`, this.counted).subscribe(c => {
      this.open(c);
      if (then) {
 then();
} else {
 this.toastr.success(this.translate.instant('ERP.SAVED'));
}
    }, e => this.error(e));
  }

  post() {
    this.save(() => this.erp.post(`/inventory/counts/${this.current.id}/post`, {}).subscribe(c => {
      this.open(c);
      this.toastr.success(this.translate.instant(c.status === 'POSTED' ? 'ERP.COUNT.POSTED' : 'ERP.COUNT.WAITS'));
      this.load();
    }, e => this.error(e)));
  }

  cancel() {
    this.erp.post(`/inventory/counts/${this.current.id}/cancel`, {}).subscribe(c => {
 this.open(c); this.load();
},
      e => this.error(e));
  }

  private error(e: any) {
    this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED'));
  }
}
