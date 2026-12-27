import { Component, OnInit, ViewChild } from '@angular/core';
// import { StorageService } from '../../shared/services/storage.service';
// import { StoreService } from '../../store-management/services/store.service';
import { LocalDataSource } from 'angular2-smart-table';
import { Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { SharedService } from '../services/shared.service';
import { ToastrService } from 'ngx-toastr';
import { asList } from '../../shared/utils/as-list';
@Component({
    selector: 'ngx-packages-list',
    templateUrl: './packages-list.component.html',
    styleUrls: ['./packages-list.component.scss'],
    standalone: false,
})
export class PackagesListComponent implements OnInit {
  @ViewChild('item', { static: false }) accordion;
  source: LocalDataSource = new LocalDataSource();
  loadingList = false;
  settings = {};
  // stores: Array<any> = [];
  // selectedStore: String = '';
  // perPage = 10;
  // paginator
  perPage = 10;
  currentPage = 1;
  totalCount;

  constructor(
    private router: Router,
    private translate: TranslateService,
    private sharedService: SharedService,
    private toastr: ToastrService,
  ) {
    this.getPackagesList();
  }

  ngOnInit() {
    this.translate.onLangChange.subscribe((lang) => {
      this.getPackagesList();
    });
  }

  getPackagesList() {
    this.loadingList = true;
    this.sharedService.getPackaging()
      .subscribe(data => {
        this.loadingList = false;
        this.source.load(asList(data));
      }, error => {

      });
    this.setSettings();
  }

  setSettings() {
    const me = this;
    this.settings = {
      noDataMessage: this.translate.instant('COMMON.NO_ITEMS'),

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
        code: {
          title: this.translate.instant('PACKAGING.CODE'),
          type: 'string',
          isFilterable: false,
        },
        shippingWidth: {
          title: this.translate.instant('PACKAGING.WIDTH'),
          type: 'double',
          isFilterable: false,
        },
        shippingHeight: {
          title: this.translate.instant('PACKAGING.HEIGHT'),
          type: 'double',
          isFilterable: false,
        },
        shippingLength: {
          title: this.translate.instant('PACKAGING.LENGTH'),
          type: 'double',
          isFilterable: false,
        },
        shippingWeight: {
          title: this.translate.instant('PACKAGING.WEIGHT'),
          type: 'double',
          isFilterable: false,
        },

        type: {
          title: this.translate.instant('PACKAGING.TYPE'),
          type: 'string',
          isFilterable: false,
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

  }
  delete(e) {
    this.loadingList = true;
    this.sharedService.deletePackaging(e.data.code)
      .subscribe(res => {
        this.loadingList = false;
        this.toastr.success('Packages has been deleted successfully');
        this.getPackagesList();
      }, error => {
        this.loadingList = false;

      });
  }
  route(e) {
    if (e.action == 'delete') {
      this.delete(e);
    } if (e.action == 'edit') {
      localStorage.setItem('packagesID', e.data.code);
      this.router.navigate(['pages/shipping/packaging/add']);
    }
  }
  addPackages() {
    localStorage.setItem('packagesID', '');
    this.router.navigate(['pages/shipping/packaging/add']);
  }
}
