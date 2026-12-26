import { Component, OnInit } from '@angular/core';
import { LocalDataSource } from 'angular2-smart-table';
import { Router } from '@angular/router';
import { StorageService } from '../../shared/services/storage.service';
import { CustomersService } from '../services/customer.service';
import { StoreService } from '../../store-management/services/store.service';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { ErrorService } from '../../shared/services/error.service';
import { SecurityService } from '../../shared/services/security.service';
import { asList } from '../../shared/utils/as-list';

@Component({
    selector: 'ngx-list',
    templateUrl: './list.component.html',
    styleUrls: ['./list.component.scss'],
    standalone: false,
})
export class ListComponent implements OnInit {
  source: any = new LocalDataSource();
  settings = {};
  search_text = '';
  loadingList = false;
  perPage = 10;
  currentPage = 1;
  totalCount;
  stores: Array<any> = [];
  selectedStore: String = '';
  searchValue = '';
  params = this.loadParams();
  /** Only platform admins may change or delete an account; the API refuses the others (ADR 0017). */
  readonly canChangeAccounts = !!this.securityService.isSuperAdmin();
  constructor(
    private customersService: CustomersService,
    public router: Router,
    private toastr: ToastrService,
    private storageService: StorageService,
    private storeService: StoreService,
    private translate: TranslateService,
    private errorService: ErrorService,
    private securityService: SecurityService,
  ) {
    this.getStoreList();
    this.selectedStore = this.storageService.getMerchant();

    this.translate.onLangChange.subscribe((lang) => {
      this.params.lang = this.storageService.getLanguage();
      this.getCustomers();
    });
  }
  ngOnInit() {
    this.getCustomers();
  }
  getStoreList() {
    this.storeService.getListOfMerchantStoreNames({ store: '' })
      .subscribe(res => {
        asList(res).forEach((store) => {
          this.stores.push({ value: store.code, label: store.code });
        });
      });
  }
  loadParams() {

    return {
      store: this.storageService.getMerchant(),
      lang: this.storageService.getLanguage(),
      count: this.perPage,
      page: 0,
    };
  }
  getCustomers() {
    this.params.page = (this.currentPage - 1) * this.perPage;

    this.loadingList = true;
    this.customersService.getCustomers(this.params)
      .subscribe(customer => {
        this.loadingList = false;
        this.source.load(asList(customer?.customers));
        this.totalCount = customer.totalPages;
      }, error => {
        this.errorService.error('ERROR.SYSTEM_ERROR', error);
      });
    this.setSettings();
  }
  setSettings() {
    this.settings = {

      actions: this.canChangeAccounts && {
        columnTitle: this.translate.instant('ORDER.ACTIONS'),
        add: false,
        edit: false,
        delete: false,
        position: 'right',
        custom: [
          {
            name: 'edit',
            title: '<i class="nb-edit"></i>',
          },
          {
            name: 'delete',
            title: '<i class="nb-trash"></i>',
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
          isFilterable: false,
        },
        storeCode: {
          title: this.translate.instant('STORE.MERCHANT_STORE'),
          type: 'string',
        },
        firstName: {
          title: this.translate.instant('ORDER_FORM.FIRST_NAME'),
          type: 'string',
          isFilterable: false,
        },
        lastName: {
          title: this.translate.instant('ORDER_FORM.LAST_NAME'),
          type: 'string',
        },
        emailAddress: {
          title: this.translate.instant('USER_FORM.EMAIL_ADDRESS'),
          type: 'string',
        },
      },
    };
  }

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
    this.getCustomers();
  }
  onSearch(query: string = '') {

    if (query.length == 0) {
      this.searchValue = null;
      return;
    }

    this.params['name'] = query;
    this.getCustomers();
    this.searchValue = query;

  }
  resetSearch() {
    this.searchValue = null;
    this.params = this.loadParams();
    this.getCustomers();
  }
  addCustomer() {
    localStorage.setItem('customerid', '');
    this.router.navigate(['/pages/customer/add']);
  }
  onSelectStore(e) {
    this.params['store'] = e?.value ?? this.storageService.getMerchant();
    this.getCustomers();
  }

  onClickAction(event) {
    switch (event.action) {
      case 'edit':
        this.onEdit(event);
        break;
      case 'delete':
        this.onDelete(event);
        break;

    }
  }

  onEdit(event) {
    localStorage.setItem('customerid', event.data.id);
    this.router.navigate(['/pages/customer/add']);
  }



  onDelete(event) {
    console.log('DELETE');
    localStorage.setItem('customerid', null);
    //TODO dialog

    this.customersService.deleteCustomer(event.data.id, event.data.storeCode || localStorage.getItem('merchant'))
    .subscribe(data => {
      this.errorService.success('COMMON.SUCCESS_REMOVE');
      this.getCustomers();
    }, error => {
      this.errorService.error('ERROR.SYSTEM_ERROR', error);
    });
  }
}
