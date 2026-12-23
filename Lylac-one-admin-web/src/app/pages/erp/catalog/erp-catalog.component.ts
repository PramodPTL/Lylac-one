import { Component, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';
import { asList } from '../../shared/utils/as-list';

/**
 * Product master (plan V2.1 to V2.3): each product's ERP details, pack units, and its link to the
 * shared medicine master that the platform admin keeps (D5, D6, D8).
 */
@Component({
  selector: 'ngx-erp-catalog',
  templateUrl: './erp-catalog.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpCatalogComponent implements OnInit {
  products: any[] = [];
  query = '';
  loading = true;
  selected: any = null;
  units: any[] = [];
  globals: any[] = [];
  globalQuery = '';
  profile = { baseUnit: 'UNIT', looseSaleAllowed: false, reorderLevel: 0 };
  unit = { unitCode: '', factor: 10, barcode: '', sellable: true };
  canManage = false;

  columns: ErpColumn[] = [
    { key: 'sku', title: 'ERP.COL.SKU' },
    { key: 'name', title: 'ERP.COL.PRODUCT' },
    { key: 'drugSchedule', title: 'ERP.COL.SCHEDULE' },
    { key: 'hsnCode', title: 'ERP.COL.HSN' },
    { key: 'gstRate', title: 'ERP.COL.GST_RATE', type: 'number' },
    { key: 'baseUnit', title: 'ERP.COL.BASE_UNIT' },
    { key: 'reorderLevel', title: 'ERP.COL.REORDER', type: 'number' },
    { key: 'linked', title: 'ERP.COL.LINKED', type: 'bool' },
  ];
  actions: ErpRowAction[] = [{ id: 'open', label: 'ERP.OPEN' }];
  unitColumns: ErpColumn[] = [
    { key: 'unitCode', title: 'ERP.COL.UNIT' },
    { key: 'factor', title: 'ERP.COL.FACTOR', type: 'number' },
    { key: 'barcode', title: 'ERP.COL.BARCODE' },
    { key: 'sellable', title: 'ERP.COL.SELLABLE', type: 'bool' },
  ];
  unitActions: ErpRowAction[] = [{ id: 'delete', label: 'ERP.DELETE', when: () => this.canManage }];
  globalColumns: ErpColumn[] = [
    { key: 'name', title: 'ERP.COL.NAME' },
    { key: 'genericName', title: 'ERP.COL.GENERIC' },
    { key: 'strength', title: 'ERP.COL.STRENGTH' },
    { key: 'drugSchedule', title: 'ERP.COL.SCHEDULE' },
  ];
  globalActions: ErpRowAction[] = [{ id: 'link', label: 'ERP.CAT.LINK', when: () => this.canManage }];

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  ngOnInit() {
    this.canManage = this.erp.can('products.manage');
    this.load();
  }

  load() {
    this.loading = true;
    this.erp.get('/catalog/products', this.query ? { q: this.query } : {}).subscribe(p => {
      this.products = asList(p).map(x => ({ ...x, linked: !!x.globalProductId }));
      this.loading = false;
    }, () => this.loading = false);
  }

  onAction(e: { action: string; row: any }) {
    this.selected = e.row;
    this.profile = { baseUnit: e.row.baseUnit, looseSaleAllowed: e.row.looseSaleAllowed, reorderLevel: e.row.reorderLevel };
    this.erp.get(`/catalog/products/${e.row.productId}/units`).subscribe(u => this.units = u);
    this.searchGlobal();
  }

  saveProfile() {
    this.erp.put(`/catalog/products/${this.selected.productId}/profile`, this.profile).subscribe(p => {
      this.toastr.success(this.translate.instant('ERP.SAVED'));
      this.selected = p;
      this.load();
    }, e => this.error(e));
  }

  addUnit() {
    this.erp.post(`/catalog/products/${this.selected.productId}/units`, this.unit).subscribe(() => {
      this.unit = { unitCode: '', factor: 10, barcode: '', sellable: true };
      this.erp.get(`/catalog/products/${this.selected.productId}/units`).subscribe(u => this.units = u);
    }, e => this.error(e));
  }

  onUnitAction(e: { action: string; row: any }) {
    this.erp.delete(`/catalog/units/${e.row.id}`).subscribe(() =>
      this.erp.get(`/catalog/products/${this.selected.productId}/units`).subscribe(u => this.units = u), x => this.error(x));
  }

  searchGlobal() {
    this.erp.get('/catalog/global', { q: this.globalQuery || this.selected?.name || '' }).subscribe(g => this.globals = g);
  }

  onGlobalAction(e: { action: string; row: any }) {
    this.erp.put(`/catalog/products/${this.selected.productId}/link`, { globalProductId: e.row.id }).subscribe(p => {
      this.selected = p;
      this.toastr.success(this.translate.instant('ERP.CAT.LINKED'));
      this.load();
    }, x => this.error(x));
  }

  private error(e: any) {
    this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED'));
  }
}
