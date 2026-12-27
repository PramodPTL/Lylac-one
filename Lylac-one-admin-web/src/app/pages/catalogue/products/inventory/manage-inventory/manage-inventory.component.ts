import { Component, OnInit } from '@angular/core';
import { DomSanitizer } from '@angular/platform-browser';
import { ActivatedRoute, Router } from '@angular/router';

import { LocalDataSource } from 'angular2-smart-table';
import { ProductService } from '../../services/product.service';
import { NbDialogService } from '@nebular/theme';
import { TranslateService } from '@ngx-translate/core';
import { InventoryService } from '../../services/inventory.service';
import { ShowcaseDialogComponent } from '../../../../shared/components/showcase-dialog/showcase-dialog.component';
import { StorageService } from '../../../../shared/services/storage.service';
import { ToastrService } from 'ngx-toastr';
import { asList } from '../../../../shared/utils/as-list';

@Component({
    selector: 'ngx-manage-inventory',
    templateUrl: './manage-inventory.component.html',
    styleUrls: ['./manage-inventory.component.scss'],
    standalone: false,
})
export class ManageInventoryComponent implements OnInit {

  source: LocalDataSource = new LocalDataSource();
  loadingList = false;
  stores = [];
  product;
  productId;
  // paginator
  perPage = 10;
  currentPage = 1;
  totalCount;

  // server params
  params = {
    count: this.perPage,
    page: 0,
    lang: this.storageService.getLanguage(),
  };
  settings = {};

  constructor(
    private productService: ProductService,
    private dialogService: NbDialogService,
    private translate: TranslateService,
    private activatedRoute: ActivatedRoute,
    private inventoryService: InventoryService,
    private _sanitizer: DomSanitizer,
    private router: Router,
    private storageService: StorageService,
    private toastr: ToastrService,
  ) {

    this.productId = this.activatedRoute.snapshot.paramMap.get('productId');
    this.productService.getProductById(this.productId).subscribe(product => {
      this.product = product;
    });
  }

  ngOnInit() {
    this.productService.getProductById(this.productId).subscribe(product => {
      this.product = product;
    });
    this.getList();
    this.translate.onLangChange.subscribe((lang) => {
      this.params.lang = this.storageService.getLanguage();
      this.getList();
    });
  }

  getList() {
    this.loadingList = true;
    const id = (this.product && this.product.id) || this.productId;
    this.params.page = this.currentPage - 1;
    this.inventoryService.getListOfInventories(id, this.params)
      .subscribe(res => {
        this.totalCount = res.recordsTotal;
        this.source.load(asList(res?.items));
        this.loadingList = false;
      });
    this.setSettings();
  }

  setSettings() {
    this.settings = {
      noDataMessage: this.translate.instant('COMMON.NO_ITEMS'),
      mode: 'external',
      hideSubHeader: true,
      actions: {
        columnTitle: this.translate.instant('ORDER.ACTIONS'),

        add: false,
        edit: false,
        delete: false,
        position: 'right',
        sort: true,
        custom: [
          { name: 'details', title: `<i class="nb-edit" title="${this.translate.instant('COMMON.EDIT')}"></i>` },
          { name: 'remove', title: `<i class="nb-trash" title="${this.translate.instant('COMMON.DELETE')}"></i>` },
        ],
      },
      pager: { display: false, perPage: Number.MAX_SAFE_INTEGER },
      columns: {
        store: {
          title: this.translate.instant('INVENTORY.INVENTORY_STORE'),
          type: 'string',
          isEditable: false,
          valuePrepareFunction: (store) => store.code,
        },
        owner: {
          title: this.translate.instant('INVENTORY.INVENTORY_OWNER'),
          type: 'string',
          isEditable: false,
          valuePrepareFunction: (owner) => owner ? owner : 'null',
        },
        quantity: {
          title: this.translate.instant('PRODUCT.QTY'),
          type: 'number',
          isEditable: true,
        },
        prices: {
          title: this.translate.instant('PRODUCT.PRICE'),
          type: 'string',
          isEditable: true,
          valuePrepareFunction: (prices) => (prices.length && prices[0].originalPrice) ? prices[0].originalPrice : 'null',
        },
        creationDate: {
          title: this.translate.instant('PRODUCT.CREATION_DATE'),
          type: 'string',
          isEditable: false,
        },
      },
    };
  }

  route(event) {
    switch (event.action) {
      case 'details':
        this.router.navigate([`pages/catalogue/products/${this.product.id}/inventory/${event.data.id}`]);
        break;
      case 'remove':
        this.dialogService.open(ShowcaseDialogComponent, {})
          .onClose.subscribe(res => {
            if (res) {
              this.inventoryService.deleteProduct((this.product && this.product.id) || this.productId, event.data.id)
                .subscribe((data) => {
                  this.toastr.success(this.translate.instant('INVENTORY.INVENTORY_REMOVED'));
                  this.getList();
                });
            }
          });
    }
  }

  // paginator
  changePage(event) {
    switch (event.action) {
      case 'onPage': {
        this.currentPage = event.data;
        break;
      }
      case 'onPrev': {
        this.currentPage--;
        break;
      }
      case 'onNext': {
        this.currentPage++;
        break;
      }
      case 'onFirst': {
        this.currentPage = 1;
        break;
      }
      case 'onLast': {
        this.currentPage = event.data;
        break;
      }
    }
    this.getList();
  }

}
