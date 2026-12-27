import { Component, Input, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { DomSanitizer } from '@angular/platform-browser';

import { LocalDataSource } from 'angular2-smart-table';
import { ProductService } from '../../services/product.service';
import { NbDialogService } from '@nebular/theme';
import { TranslateService } from '@ngx-translate/core';
import { InventoryService } from '../../services/inventory.service';
import { ShowcaseDialogComponent } from '../../../../shared/components/showcase-dialog/showcase-dialog.component';

@Component({
    selector: 'ngx-prices-list',
    templateUrl: './prices-list.component.html',
    styleUrls: ['./prices-list.component.scss'],
    standalone: false,
})
export class PricesListComponent implements OnInit {
  @Input() prices;
  source: LocalDataSource = new LocalDataSource();
  loadingList = false;

  // paginator
  perPage = 10;
  currentPage = 1;
  totalCount;

  settings = {};

  params = {
    productId: '',
    inventoryId: '',
  };

  constructor(
    private productService: ProductService,
    private dialogService: NbDialogService,
    private translate: TranslateService,
    private activatedRoute: ActivatedRoute,
    private inventoryService: InventoryService,
    private _sanitizer: DomSanitizer,
    private router: Router,
  ) {
    this.params.productId = this.activatedRoute.snapshot.paramMap.get('productId');
    this.params.inventoryId = this.activatedRoute.snapshot.paramMap.get('inventoryId');
  }

  ngOnInit() {
    this.getList();
  }

  getList() {
    this.prices = (this.prices && this.prices.length) ? this.prices : [];
    this.source.load(this.prices);
    this.setSettings();
    this.translate.onLangChange.subscribe((event) => {
      this.setSettings();
    });
  }

  setSettings() {
    this.settings = {
      noDataMessage: this.translate.instant('COMMON.NO_ITEMS'),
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
        const path = `pages/catalogue/products/${this.params.productId}/` +
          `inventory/${this.params.inventoryId}/price/${event.data.id}`;
        this.router.navigate([path]);
        break;
      case 'remove':
        this.dialogService.open(ShowcaseDialogComponent, {})
          .onClose.subscribe(res => {
            if (res) {
              // todo remove price item from list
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
