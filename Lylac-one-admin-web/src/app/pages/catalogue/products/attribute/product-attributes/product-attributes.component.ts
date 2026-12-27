import { Location } from '@angular/common';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { NbDialogService } from '@nebular/theme';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { Subscription } from 'rxjs';
import { filter, finalize, switchMap } from 'rxjs/operators';

import { StorageService } from '../../../../shared/services/storage.service';
import { ConfirmService } from '../../../../shared/ui/confirm-dialog/confirm.service';
import { DataColumn, RowAction } from '../../../../shared/ui/data-table/data-table.component';
import { asList } from '../../../../shared/utils/as-list';
import { ProductAttributesService } from '../../services/product-attributes.service';
import { ProductService } from '../../services/product.service';
import { AttributeFormComponent } from '../attribute-form/attribute-form.component';

/** The options a customer can choose for this product, such as a pack size. */
@Component({
  selector: 'ngx-product-attributes',
  templateUrl: './product-attributes.component.html',
  styleUrls: ['./product-attributes.component.scss'],
  standalone: false,
})
export class ProductAttributesComponent implements OnInit, OnDestroy {
  readonly columns: DataColumn[] = [
    { key: 'option.code', title: 'PRODUCT_ATTRIBUTES.OPTION_NAME' },
    { key: 'optionValue.code', title: 'PROPERTY.VALUE' },
    { key: 'productAttributePrice', title: 'PRODUCT_ATTRIBUTES.PRICE' },
  ];
  readonly actions: RowAction[] = [
    { id: 'edit', label: 'PRODUCT_FORM.EDIT' },
    { id: 'remove', label: 'COMMON.DELETE' },
  ];
  readonly perPage = 20;

  rows: any[] = [];
  total = 0;
  page = 1;
  loading = false;
  failed = false;

  private id: string;
  private subs = new Subscription();

  constructor(
    private attributes: ProductAttributesService,
    private productService: ProductService,
    private storageService: StorageService,
    private router: Router,
    private location: Location,
    private dialogs: NbDialogService,
    private confirm: ConfirmService,
    private toastr: ToastrService,
    private translate: TranslateService,
  ) { }

  ngOnInit() {
    this.id = this.productService.getProductIdRoute(this.router, this.location);
    // the anchor belongs to the product page; it is not there when this component is shown elsewhere
    document.getElementById('tabs')?.scrollIntoView();
    this.load();
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  load() {
    this.loading = true;
    this.failed = false;
    this.subs.add(this.attributes.getListOfProductsAttributes(this.id, {
      store: this.storageService.getMerchant(), lang: '_all', count: this.perPage, page: this.page - 1,
    }).pipe(finalize(() => this.loading = false)).subscribe({
      next: res => {
        // the display-only ones are the properties, on their own tab
        this.rows = asList<any>(res?.attributes).filter(a => a.attributeDisplayOnly === false);
        this.total = res?.recordsTotal || 0;
      },
      error: () => this.failed = true,
    }));
  }

  onAction({ action, row }: { action: string; row: any }) {
    if (action === 'edit') {
      this.edit(row.id);
    } else {
      this.remove(row);
    }
  }

  edit(attributeId?: number) {
    this.subs.add(this.dialogs.open(AttributeFormComponent, { context: { productId: this.id, attributeId } })
      .onClose.subscribe(() => this.load()));
  }

  remove(row: any) {
    this.subs.add(this.confirm.ask({
      heading: 'PRODUCT_FORM.DELETE_VALUE', text: 'PRODUCT_FORM.DELETE_OPTION_TEXT', confirm: 'COMMON.DELETE', danger: true,
      params: { name: `${row.option?.code}: ${row.optionValue?.code}` },
    }).pipe(
      filter(yes => yes),
      switchMap(() => this.attributes.deleteAttribute(this.id, row.id)),
    ).subscribe({
      next: () => {
        this.toastr.success(this.translate.instant('PRODUCT_ATTRIBUTES.PRODUCT_ATTRIBUTES_REMOVED'));
        this.load();
      },
      error: err => this.toastr.error(err?.error?.message || this.translate.instant('PRODUCT_FORM.DELETE_FAILED')),
    }));
  }
}
