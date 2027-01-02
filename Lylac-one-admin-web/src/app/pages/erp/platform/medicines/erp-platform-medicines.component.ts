import { Component, OnInit, ViewChild } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { map } from 'rxjs/operators';

import { FilterSelect } from '../../../shared/ui/filter-bar/filter-bar.component';
import { asList } from '../../../shared/utils/as-list';
import { languageOf, Memo } from '../../../shared/utils/memo';
import { ListPage, PagedList } from '../../../shared/utils/paged-list';
import { ErpService } from '../../services/erp.service';
import { ErpColumn, ErpRowAction } from '../../shared/erp-table.component';
import { ErpMedicineFormComponent } from './erp-medicine-form.component';
import { ErpMedicineLoadComponent } from './erp-medicine-load.component';
import { Medicine, unitsText } from '../../shared/medicine';

/**
 * Lylac-One's shared medicine list (docs/v2/medicine-list-plan.md, phase 2): every pharmacy adds products from it.
 * Platform users read it; those with platform.products.manage add, change, retire and load medicines.
 */
@Component({
  selector: 'ngx-erp-platform-medicines',
  templateUrl: './erp-platform-medicines.component.html',
  styleUrls: ['../../erp.component.scss', '../../erp-page.scss'],
  standalone: false,
})
export class ErpPlatformMedicinesComponent implements OnInit {
  @ViewChild(ErpMedicineFormComponent) medicineForm: ErpMedicineFormComponent;
  @ViewChild(ErpMedicineLoadComponent) medicineLoad: ErpMedicineLoadComponent;

  canManage = false;
  failed = false;
  /** The medicine in the form; `{}` is a new one. */
  editing: Medicine | null = null;
  loadingFile = false;
  classes: any[] = [];

  readonly list = new PagedList<any>(p => this.erp.getPage<Medicine>('/platform/products', p).pipe(
    map((page: ListPage<Medicine>) => ({ ...page, items: page.items.map(m => this.row(m)) }))),
    { size: 50 });
  readonly columns: ErpColumn[] = [
    { key: 'name', title: 'ERP.COL.NAME', sort: 'name' },
    { key: 'strength', title: 'ERP.COL.STRENGTH' },
    { key: 'manufacturer', title: 'ERP.MED.MAKER', sort: 'manufacturer' },
    { key: 'units', title: 'ERP.MED.UNITS' },
    { key: 'gst', title: 'ERP.COL.GST_RATE' },
    { key: 'hsnCode', title: 'ERP.COL.HSN' },
    { key: 'drugSchedule', title: 'ERP.COL.SCHEDULE' },
    { key: 'complete', title: 'ERP.MED.COMPLETE', type: 'bool', yesTone: 'success' },
    { key: 'status', title: 'ERP.COL.STATUS', type: 'badge' },
  ];
  readonly actions: ErpRowAction[] = [
    { id: 'edit', label: 'ERP.MED.EDIT', when: () => this.canManage },
    { id: 'retire', label: 'ERP.MED.RETIRE', when: r => this.canManage && r.status === 'ACTIVE' },
    { id: 'restore', label: 'ERP.MED.RESTORE', when: r => this.canManage && r.status === 'RETIRED' },
  ];

  private readonly memo = new Memo();

  constructor(private erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  get selects(): FilterSelect[] {
    const text = (key: string) => this.translate.instant(key);
    return this.memo.get('selects', languageOf(this.translate), () => [{
      key: 'status', label: text('ERP.COL.STATUS'), all: text('ERP.MED.ALL'),
      options: [
        { value: 'ACTIVE', label: text('ERP.MED.ACTIVE') },
        { value: 'RETIRED', label: text('ERP.MED.RETIRED') },
      ],
    }]);
  }

  ngOnInit() {
    this.erp.getQuietly('/platform/me').subscribe(me => {
      this.canManage = asList<string>(me?.permissions).includes('platform.products.manage');
      this.erp.getQuietly('/platform/tax-classes').subscribe(list => {
        this.classes = asList(list);
        this.list.load();
      }, () => this.list.load());
    }, () => this.failed = true);
  }

  onAction(e: { action: string; row: any }) {
    const medicine: Medicine = e.row.medicine;
    if (e.action === 'edit') {
      this.editing = medicine;
      return;
    }
    const status = e.action === 'retire' ? 'RETIRED' : 'ACTIVE';
    this.erp.putQuietly(`/platform/products/${medicine.id}`, { ...medicine, status }).subscribe(
      () => this.changed(), x => this.toastr.error(x?.error?.message || this.translate.instant('ERP.FAILED')));
  }

  /** A load that was stopped has added some medicines, so the list is read again. */
  closeFile() {
    this.loadingFile = false;
    this.list.load();
  }

  changed() {
    this.editing = null;
    this.loadingFile = false;
    this.toastr.success(this.translate.instant('ERP.SAVED'));
    this.list.load();
  }

  private row(m: Medicine) {
    const tax = this.classes.find(c => c.id === m.taxClassId);
    return { ...m, medicine: m, units: unitsText(m), gst: tax ? tax.name : m.gstRate == null ? '' : `${m.gstRate}%` };
  }
}
