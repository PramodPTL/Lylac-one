import { Component, OnInit, Optional, ViewChild } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpAddFromListComponent } from './from-list/erp-add-from-list.component';
import { ErpProductFormComponent } from './product-form/erp-product-form.component';
import { ErpUnitSetupComponent } from '../shared/unit-setup/erp-unit-setup.component';
import { PackRow, rowsFromUnits, UnitSetup } from '../shared/unit-setup/unit-setup';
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
  @ViewChild(ErpAddFromListComponent) fromList: ErpAddFromListComponent;
  @ViewChild(ErpUnitSetupComponent) unitSetup: ErpUnitSetupComponent;
  /** The branch's products, paged, searched and sorted by the API (ADR 0050). */
  readonly productList = new PagedList(p => this.erp.getPage('/catalog/products', p).pipe(
    map(page => ({ ...page, items: page.items.map(x => ({ ...x, linked: !!x.globalProductId })) }))),
  { size: 50, storageKey: 'erp.catalog.products' });
  selected: any = null;
  units: any[] = [];
  globals: any[] = [];
  globalQuery = '';
  profile = { baseUnit: 'UNIT', looseSaleAllowed: false, reorderLevel: 0 };
  /** The selected product's units, as the shared unit form shows them (units plan, phase 2). */
  setup: UnitSetup = null;
  canManage = false;
  adding = false;
  /** Adding from Lylac-One's medicine list (docs/v2/medicine-list-plan.md). */
  picking = false;
  /**
   * A change of packs that changes what one online unit is waits here for the shop price of the new unit
   * (units plan, phase 1): the add or delete is sent again with it.
   */
  priceChange: {
    retry: (shopPrice: number) => void;
    oldUnit: string;
    oldFactor: number;
    newUnit: string;
    newFactor: number;
    oldPrice: number;
    shopPrice: number;
  } = null;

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
  globalColumns: ErpColumn[] = [
    { key: 'name', title: 'ERP.COL.NAME' },
    { key: 'genericName', title: 'ERP.COL.GENERIC' },
    { key: 'strength', title: 'ERP.COL.STRENGTH' },
    { key: 'drugSchedule', title: 'ERP.COL.SCHEDULE' },
  ];
  globalActions: ErpRowAction[] = [{ id: 'link', label: 'ERP.CAT.LINK', when: () => this.canManage }];

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService,
              @Optional() private route?: ActivatedRoute) { }

  ngOnInit() {
    this.canManage = this.erp.can('products.manage');
    this.load();
    // the store admin's product form links here to set up a product's units (units plan, phase 5)
    const product = this.route?.snapshot?.queryParamMap?.get('product');
    if (product && /^\d+$/.test(product)) {
      this.erp.get(`/catalog/products/${product}`).subscribe(p => this.onAction({ action: 'open', row: p }));
    }
  }

  load() {
    this.productList.load();
  }

  added(product: any) {
    this.adding = false;
    this.toastr.success(this.translate.instant('ERP.NEWP.ADDED', { name: product.name }));
    this.load();
  }

  addedFromList(products: any[]) {
    this.picking = false;
    this.toastr.success(this.translate.instant('ERP.FROML.ADDED', { count: products.length }));
    this.load();
  }

  onAction(e: { action: string; row: any }) {
    this.selected = e.row;
    this.profile = { baseUnit: e.row.baseUnit, looseSaleAllowed: e.row.looseSaleAllowed, reorderLevel: e.row.reorderLevel };
    this.readUnits(e.row);
    this.searchGlobal();
  }

  saveProfile(stockCountUnchanged = false) {
    const u = this.setup;
    const content = u && u.contentQuantity != null && (u.contentQuantity as any) !== '' && u.contentUnit;
    const body = u ? {
      baseUnit: u.baseUnit, looseSaleAllowed: u.looseSaleAllowed, reorderLevel: this.profile.reorderLevel,
      contentQuantity: content ? +u.contentQuantity : null, contentUnit: content ? u.contentUnit : '',
    } : this.profile;
    this.profile.baseUnit = body.baseUnit;
    const url = `/catalog/products/${this.selected.productId}/profile`;
    this.erp.put(url, { ...body, stockCountUnchanged }).subscribe(p => {
      this.toastr.success(this.translate.instant('ERP.SAVED'));
      this.selected = p;
      this.readUnits(p);
      this.load();
    }, e => {
      // a new base unit converts nothing, so what was counted in the old one must already be one new unit
      const code = e?.error?.code;
      const ask = code === 'BASE_UNIT_HAS_STOCK' ? 'ERP.CAT.BASE_UNIT_CONFIRM'
        : code === 'BASE_UNIT_HAS_HISTORY' ? 'ERP.CAT.BASE_UNIT_HISTORY' : null;
      const names = { from: this.selected.baseUnit, to: this.profile.baseUnit };
      if (!ask) {
        this.error(e);
      } else if (window.confirm(this.translate.instant(ask, names))) {
        this.saveProfile(true);
      }
    });
  }

  /** A pack typed in the unit form: by its size when it holds the base unit, else by what it holds. */
  addPack(row: PackRow, shopPrice?: number) {
    const holdsBase = row.of === this.setup.baseUnit;
    const body: any = { unitCode: row.unitCode, barcode: (row.barcode ?? '').trim() || null, sellable: row.sellable,
      ...(holdsBase ? { factor: +row.holds } : { contains: { unit: row.of, quantity: +row.holds } }) };
    if (shopPrice != null) {
      body.shopPrice = shopPrice;
    }
    this.erp.post(`/catalog/products/${this.selected.productId}/units`, body).subscribe(() => {
      this.unitSetup?.clearDraft();
      this.unitsChanged();
    }, e => this.unitRefused(e, price => this.addPack(row, price)));
  }

  /** A saved pack's barcode or sale changed in the unit form. */
  changePack(row: PackRow, shopPrice?: number) {
    const body: any = { barcode: (row.barcode ?? '').trim() || null, sellable: row.sellable };
    if (shopPrice != null) {
      body.shopPrice = shopPrice;
    }
    this.erp.put(`/catalog/units/${row.id}`, body).subscribe(() => this.unitsChanged(),
      e => {
        this.unitRefused(e, price => this.changePack(row, price));
        if (!this.priceChange) {
          this.readUnits(this.selected);
        }
      });
  }

  deleteUnit(row: any, shopPrice?: number) {
    const query = shopPrice == null ? '' : `?shopPrice=${encodeURIComponent(shopPrice)}`;
    this.erp.delete(`/catalog/units/${row.id}${query}`).subscribe(() => this.unitsChanged(),
      x => this.unitRefused(x, price => this.deleteUnit(row, price)));
  }

  /** The packs as rows of the unit form; the saved base unit, content and loose sale come with them. */
  readUnits(product: any) {
    this.erp.get(`/catalog/products/${product.productId}/units`).subscribe(u => {
      this.units = u;
      this.setup = { baseUnit: product.baseUnit, contentQuantity: product.contentQuantity ?? null,
        contentUnit: product.contentUnit ?? '', looseSaleAllowed: !!product.looseSaleAllowed,
        packs: rowsFromUnits(product.baseUnit, u ?? []) };
    });
  }

  /** Sends the waiting change of packs again with the shop price of one new online unit. */
  savePriceChange() {
    const change = this.priceChange;
    if (change && change.shopPrice > 0) {
      this.priceChange = null;
      change.retry(change.shopPrice);
    }
  }

  /** The shop would sell another quantity at the old price: the new price is asked for, else the error shown. */
  private unitRefused(e: any, retry: (shopPrice: number) => void) {
    const d = e?.error?.details;
    if (e?.error?.code !== 'ONLINE_UNIT_CHANGES' || !d) {
      this.error(e);
      return;
    }
    this.priceChange = { retry, oldUnit: d.oldUnit, oldFactor: d.oldFactor, newUnit: d.newUnit,
      newFactor: d.newFactor, oldPrice: d.shopPrice, shopPrice: null };
  }

  /** The packs also decide what one unit is in the online shop, so the product is read again. */
  private unitsChanged() {
    const id = this.selected.productId;
    this.erp.get(`/catalog/products/${id}`).subscribe(p => {
      this.selected = p;
      this.readUnits(p);
    });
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
