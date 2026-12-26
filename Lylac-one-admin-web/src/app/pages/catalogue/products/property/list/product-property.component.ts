import { Location } from '@angular/common';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { NbDialogService } from '@nebular/theme';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { forkJoin, Subscription } from 'rxjs';
import { filter, finalize, switchMap } from 'rxjs/operators';

import { StorageService } from '../../../../shared/services/storage.service';
import { ConfirmService } from '../../../../shared/ui/confirm-dialog/confirm.service';
import { DataColumn, RowAction } from '../../../../shared/ui/data-table/data-table.component';
import { asList } from '../../../../shared/utils/as-list';
import { ProductAttributesService } from '../../services/product-attributes.service';
import { ProductService } from '../../services/product.service';
import { ProductPropertyForm } from '../form/product-property-form.component';

/** Facts shown with the product. Which ones exist depends on the product's type. */
@Component({
  selector: 'ngx-product-property',
  templateUrl: './product-property.component.html',
  styleUrls: ['./product-property.component.scss'],
  standalone: false,
})
export class ProductProperties implements OnInit, OnDestroy {
  readonly columns: DataColumn[] = [
    { key: 'option.code', title: 'PROPERTY.PROPERTY' },
    { key: 'optionValue.description.name', title: 'PROPERTY.VALUE' },
  ];
  readonly actions: RowAction[] = [
    { id: 'edit', label: 'PRODUCT_FORM.EDIT', when: () => !!this.productType },
    { id: 'remove', label: 'COMMON.DELETE' },
  ];
  readonly perPage = 50;

  product: any;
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

  get productType(): string | undefined {
    return this.product?.type?.code;
  }

  ngOnInit() {
    this.id = this.productService.getProductIdRoute(this.router, this.location);
    document.getElementById('tabs')?.scrollIntoView();
    this.load();
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  load() {
    this.loading = true;
    this.failed = false;
    this.subs.add(forkJoin([
      this.productService.getProductById(this.id),
      this.attributes.getListOfProductsAttributes(this.id, {
        lang: this.storageService.getLanguage(), count: this.perPage, page: this.page - 1,
      }),
    ]).pipe(finalize(() => this.loading = false)).subscribe({
      next: ([product, res]) => {
        this.product = product;
        this.rows = asList<any>(res?.attributes).filter(a => a.attributeDisplayOnly === true);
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
    this.subs.add(this.dialogs.open(ProductPropertyForm, {
      context: { productId: this.id, attributeId, productType: this.productType },
    }).onClose.subscribe(() => this.load()));
  }

  remove(row: any) {
    this.subs.add(this.confirm.ask({
      heading: 'PRODUCT_FORM.DELETE_VALUE', text: 'PRODUCT_FORM.DELETE_PROPERTY_TEXT', confirm: 'COMMON.DELETE', danger: true,
      params: { name: `${row.option?.code}: ${row.optionValue?.description?.name || ''}` },
    }).pipe(
      filter(yes => yes),
      switchMap(() => this.attributes.deleteAttribute(this.id, row.id)),
    ).subscribe({
      next: () => {
        this.toastr.success(this.translate.instant('PROPERTY.PRODUCT_PROPERTY_REMOVED'));
        this.load();
      },
      error: err => this.toastr.error(err?.error?.message || this.translate.instant('PRODUCT_FORM.DELETE_FAILED')),
    }));
  }
}
