import { Component, OnInit, ViewChild } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpProductFormComponent } from './product-form/erp-product-form.component';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';
import { PagedList } from '../../shared/utils/paged-list';
import { map } from 'rxjs/operators';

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
  @ViewChild(ErpProductFormComponent) productForm: ErpProductFormComponent;
  /** The branch's products, paged, searched and sorted by the API (ADR 0050). */
  readonly productList = new PagedList(p => this.erp.getPage('/catalog/products', p).pipe(
    map(page => ({ ...page, items: page.items.map(x => ({ ...x, linked: !!x.globalProductId })) }))),
  { size: 50, storageKey: 'erp.catalog.products' });
  selected: any = null;
  units: any[] = [];
  globals: any[] = [];
  globalQuery = '';
  profile = { baseUnit: 'UNIT', looseSaleAllowed: false, reorderLevel: 0 };
  unit = { unitCode: '', factor: 10, barcode: '', sellable: true };
  canManage = false;
  adding = false;

  columns: ErpColumn[] = [
    { key: 'sku', title: 'ERP.COL.SKU', sort: 'sku' },
    { key: 'name', title: 'ERP.COL.PRODUCT', sort: 'name' },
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
    this.productList.load();
  }

  added(product: any) {
    this.adding = false;
    this.toastr.success(this.translate.instant('ERP.NEWP.ADDED', { name: product.name }));
    this.load();
  }

  onAction(e: { action: string; row: any }) {
    this.selected = e.row;
    this.profile = { baseUnit: e.row.baseUnit, looseSaleAllowed: e.row.looseSaleAllowed, reorderLevel: e.row.reorderLevel };
    this.erp.get(`/catalog/products/${e.row.productId}/units`).subscribe(u => this.units = u);
    this.searchGlobal();
  }

  saveProfile(stockCountUnchanged = false) {
    this.erp.put(`/catalog/products/${this.selected.productId}/profile`, { ...this.profile, stockCountUnchanged }).subscribe(p => {
      this.toastr.success(this.translate.instant('ERP.SAVED'));
      this.selected = p;
      this.load();
    }, e => {
      // a new base unit converts nothing, so the stock must already be counted in it
      if (e?.error?.code !== 'BASE_UNIT_HAS_STOCK') {
        this.error(e);
      } else if (window.confirm(this.translate.instant('ERP.CAT.BASE_UNIT_CONFIRM',
        { from: this.selected.baseUnit, to: this.profile.baseUnit }))) {
        this.saveProfile(true);
      }
    });
  }

  addUnit() {
    this.erp.post(`/catalog/products/${this.selected.productId}/units`, this.unit).subscribe(() => {
      this.unit = { unitCode: '', factor: 10, barcode: '', sellable: true };
      this.unitsChanged();
    }, e => this.error(e));
  }

  onUnitAction(e: { action: string; row: any }) {
    this.erp.delete(`/catalog/units/${e.row.id}`).subscribe(() => this.unitsChanged(), x => this.error(x));
  }

  /** The packs also decide what one unit is in the online shop, so the product is read again. */
  private unitsChanged() {
    const id = this.selected.productId;
    this.erp.get(`/catalog/products/${id}/units`).subscribe(u => this.units = u);
    this.erp.get(`/catalog/products/${id}`).subscribe(p => this.selected = p);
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
