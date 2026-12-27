import { Component, OnInit } from '@angular/core';
import { StorageService } from '../../shared/services/storage.service';
import { StoreService } from '../../store-management/services/store.service';
import { LocalDataSource } from 'angular2-smart-table';
import { Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { SharedService } from '../services/shared.service';
import { ToastrService } from 'ngx-toastr';
import { asList } from '../../shared/utils/as-list';

@Component({
    selector: 'ngx-rules-list',
    templateUrl: './rules-list.component.html',
    styleUrls: ['./rules-list.component.scss'],
    standalone: false,
})
export class RulesListComponent implements OnInit {

  source: LocalDataSource = new LocalDataSource();
  loadingList = false;
  settings = {};
  perPage = 10;
  currentPage = 1;
  totalCount;
  stores: Array<any> = [];
  selectedStore: String = '';
  isSuperAdmin: boolean;
  constructor(
    private router: Router,
    private translate: TranslateService,
    private sharedService: SharedService,
    private toastr: ToastrService,
    private storeService: StoreService,
    private storageService: StorageService,
  ) {

    this.isSuperAdmin = this.storageService.getUserRoles().isSuperadmin;
    this.selectedStore = this.storageService.getMerchant();
    // console.log(this.selectedStore)
    this.getShippingRulesList();
  }

  ngOnInit() {
    this.translate.onLangChange.subscribe((lang) => {
      this.getShippingRulesList();
    });
    this.getStoreList();
  }
  getStoreList() {
    this.storeService.getListOfMerchantStoreNames({ store: '' })
      .subscribe(res => {
        asList(res).forEach((store) => {
          this.stores.push({ value: store.code, label: store.code });
        });
        // this.stores = res;
      });
  }
  getShippingRulesList() {
    this.loadingList = true;

    this.sharedService.getShippingRules(this.selectedStore)
      .subscribe(data => {
        console.log(data);
        this.loadingList = false;
        this.source.load(asList(data?.rules));
      }, error => {

      });

    this.loadingList = false;
    this.setSettings();
  }

  setSettings() {
    const me = this;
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
      columns: {
        id: {
          title: this.translate.instant('COMMON.ID'),
          type: 'string',
          isFilterable: false,
        },
        code: {
          title: this.translate.instant('PACKAGING.CODE'),
          type: 'string',
          isFilterable: false,
        },
        name: {
          title: this.translate.instant('RULES.NAME'),
          type: 'string',
          isFilterable: false,
        },

      },
    };


  }
  onSelectStore(e) {
    // console.log(value)
    this.selectedStore = e;
    this.getShippingRulesList();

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

  }
  delete(e) {
    console.log(e);
    this.loadingList = true;
    this.sharedService.deleteRules(e.data.id)
      .subscribe(res => {
        this.loadingList = false;
        this.toastr.success('Packages has been deleted successfully');
        this.getShippingRulesList();
      }, error => {
        this.toastr.success('Packages has been deleted fail');
        this.loadingList = false;

      });
  }
  onClickAction(e) {
    if (e.action == 'delete') {
      this.delete(e);
    } if (e.action == 'edit') {
      localStorage.setItem('rulesCode', e.data.id);
      this.router.navigate(['pages/shipping/rules/add']);
    }
  }
  createRules() {
    localStorage.setItem('rulesCode', '');
    this.router.navigate(['pages/shipping/rules/add']);
  }
}
