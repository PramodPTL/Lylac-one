import { Component, OnInit, ViewChild } from '@angular/core';

import { StorageService } from '../../shared/services/storage.service';
import { StoreService } from '../../store-management/services/store.service';
import { TaxService } from '../services/tax.service';
import { LocalDataSource } from 'angular2-smart-table';
import { Router } from '@angular/router';
// import { MalihuScrollbarService } from 'ngx-malihu-scrollbar';
import { TranslateService } from '@ngx-translate/core';
import { ShowcaseDialogComponent } from '../../shared/components/showcase-dialog/showcase-dialog.component';
import { NbDialogService } from '@nebular/theme';
import { ToastrService } from 'ngx-toastr';
import { asList } from '../../shared/utils/as-list';
@Component({
    selector: 'ngx-tax-class-list',
    templateUrl: './list.component.html',
    styleUrls: ['./list.component.scss'],
    standalone: false,
})
export class TaxClassListComponent implements OnInit {
  @ViewChild('item', { static: false }) accordion;
  source: LocalDataSource = new LocalDataSource();
  loadingList = false;
  settings = {};
  stores: Array<any> = [];
  selectedStore: String = '';
  // paginator
  perPage = 20;
  currentPage = 1;
  totalCount;
  // roles;
  searchValue = '';
  isSuperAdmin: boolean;

  params = this.loadParams();

  constructor(
    private taxService: TaxService,
    private router: Router,
    private dialogService: NbDialogService,
    // private mScrollbarService: MalihuScrollbarService,
    private translate: TranslateService,
    private storageService: StorageService,
    private storeService: StoreService,
    private toastr: ToastrService,
  ) {
    this.isSuperAdmin = this.storageService.getUserRoles().isSuperadmin;
    this.getStoreList();
    this.selectedStore = this.storageService.getMerchant();
  }
  getStoreList() {
    this.storeService.getListOfMerchantStoreNames({ store: '' })
      .subscribe(res => {

        asList(res).forEach((store) => {
          this.stores.push({ value: store.code, label: store.code });
        });
      });
  }
  ngOnInit() {
    this.getTaxClassList();
    this.translate.onLangChange.subscribe((lang) => {
      this.params.lang = this.storageService.getLanguage();
      this.getTaxClassList();
    });

  }
  loadParams() {
    return {
      // store: this.storageService.getMerchant(),
      lang: this.storageService.getLanguage(),
      count: this.perPage,
      page: 0,
    };
  }
  getTaxClassList() {
    this.params.page = this.currentPage - 1;

    this.loadingList = true;
    this.taxService.getTaxClass(this.params)
      .subscribe(data => {
        this.loadingList = false;
        // The API returns the store's whole (short) list, so the pager pages it here (ADR 0050).
        const items = asList(data?.items);
        const last = Math.max(1, Math.ceil(items.length / this.perPage));
        if (this.currentPage > last) {
          this.currentPage = last;
        }
        this.source.load(items.slice((this.currentPage - 1) * this.perPage, this.currentPage * this.perPage));
        this.totalCount = items.length;
      }, error => {
        this.loadingList = false;
        this.source.load([]);
      });
    this.setSettings();
  }

  setSettings() {
    const me = this;
    this.settings = {
      noDataMessage: this.translate.instant('COMMON.NO_ITEMS'),
      // mode: 'external',
      hideSubHeader: true,
      actions: {
        columnTitle: this.translate.instant('ORDER.ACTIONS'),
        add: false,
        edit: false,
        delete: false,
        position: 'right',
        custom: [
          {
            name: 'edit',
            title: `<i class="nb-edit" title="${this.translate.instant('COMMON.EDIT')}"></i>`,
          },
          {
            name: 'delete',
            title: `<i class="nb-trash" title="${this.translate.instant('COMMON.DELETE')}"></i>`,
          },
        ],
      },
      pager: {
        display: false,
        perPage: Number.MAX_SAFE_INTEGER,
      },
      columns: {
        id: {
          title: this.translate.instant('COMMON.ID'),
          type: 'number',
          // filterFunction(cell: any, search?: string): boolean {
          //   return true;
          // }
        },
        code: {
          title: this.translate.instant('COMMON.CODE'),
          type: 'string',
        },
        name: {
          title: this.translate.instant('COMMON.NAME'),
          type: 'string',
        },
      },
    };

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
    this.getTaxClassList();
  }

  onSelectStore(e) {
    this.params['store'] = e;
    this.getTaxClassList();
  }
  route(event) {
    console.log(event);
    switch (event.action) {
      case 'edit':
        this.editTaxClass(event);
        // this.onEdit(event);
        break;
      case 'delete':
        this.onDelete(event);
        break;

    }
  }
  onDelete(event) {
    // console.log(data.data.id)
    this.loadingList = true;
    this.dialogService.open(ShowcaseDialogComponent, {})
      .onClose.subscribe(res => {
        if (res) {
          this.taxService.deleteTaxClass(event.data.id)
            .subscribe(result => {
              this.loadingList = false;

              this.toastr.success('Tax class has been deleted successfully');
              this.getTaxClassList();
              event.confirm.resolve();
            });
        } else {
          this.loadingList = false;
          event.confirm.reject();
        }
      });
  }
  createTaxClass() {
    localStorage.setItem('classId', '');
    this.router.navigate(['pages/tax-management/classes-add']);
  }
  editTaxClass(event) {
    localStorage.setItem('classId', event.data.code);
    this.router.navigate(['pages/tax-management/classes-add']);
  }

}
