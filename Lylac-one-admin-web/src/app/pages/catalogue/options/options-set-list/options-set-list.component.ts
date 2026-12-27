import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';

import { OptionService } from '../services/option.service';
import { LocalDataSource } from 'angular2-smart-table';
import { TranslateService } from '@ngx-translate/core';
import { ShowcaseDialogComponent } from '../../../shared/components/showcase-dialog/showcase-dialog.component';
import { NbDialogService } from '@nebular/theme';
import { ToastrService } from 'ngx-toastr';
import { asList } from '../../../shared/utils/as-list';
@Component({
    selector: 'ngx-options-set-list',
    templateUrl: './options-set-list.component.html',
    styleUrls: ['./options-set-list.component.scss'],
    standalone: false,
})
export class OptionsSetListComponent implements OnInit {
  source: LocalDataSource = new LocalDataSource();
  loadingList = false;
  settings = {};

  constructor(
    private optionService: OptionService,
    private translate: TranslateService,
    private router: Router,
    private dialogService: NbDialogService,
    private toastr: ToastrService,

  ) {
  }

  ngOnInit() {
    this.getList();
  }

  getList() {

    this.loadingList = true;
    this.optionService.getListOfOptionsSet().subscribe((res) => {
      this.source.load(asList(res));
      this.loadingList = false;
    });
    this.setSettings();
    this.translate.onLangChange.subscribe((lang) => {
      this.setSettings();
    });
  }

  setSettings() {
    this.settings = {
      noDataMessage: this.translate.instant('COMMON.NO_ITEMS'),
      hideSubHeader: true,
      actions: {
        columnTitle: this.translate.instant('ORDER.ACTIONS'),
        add: false,
        edit: false,
        delete: false,
        position: 'right',
        sort: true,
        custom: [
          { name: 'edit', title: `<i class="nb-edit" title="${this.translate.instant('COMMON.EDIT')}"></i>` },
          { name: 'remove', title: `<i class="nb-trash" title="${this.translate.instant('COMMON.DELETE')}"></i>` },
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
        code: {
          title: this.translate.instant('COMMON.CODE'),
          type: 'string',
          isFilterable: false,
        },
        option: {
          title: this.translate.instant('PRODUCT_ATTRIBUTES.OPTION_NAME'),
          type: 'string',
          isFilterable: true,
          valuePrepareFunction: (value) => value.name,
        },
        values: {
          title: this.translate.instant('COMPONENTS.OPTIONS_VALUE'),
          type: 'string',
          isFilterable: false,
          valuePrepareFunction: (data) => {
            if(data != null) {
              const value = data.map(a => a.name).join(', ');
              return value;
            }
          },
        },
        productTypes: {
          title: this.translate.instant('COMPONENTS.PRODUCT_TYPES'),
          type: 'string',
          isFilterable: false,
          valuePrepareFunction: (data) => {
            if(data != null) {
              const value = data.map(a => a.name).join(', ');
              return value;
            }
          },
        },
      },
    };
  }

  deleteRecord(event) {
    //console.log(event);
    this.dialogService.open(ShowcaseDialogComponent, {})
      .onClose.subscribe(res => {
        if (res) {
          // event.confirm.resolve();
          this.optionService.deleteOptionSet(event.data.id)
            .subscribe(result => {
              this.toastr.success(this.translate.instant('OPTION.SET_OPTION_REMOVED'));
              this.getList();
            });
        } else {
          //TODO generic error page
          // event.confirm.reject();
        }
      });
  }


  onClickAction(event) {
    switch (event.action) {
      case 'edit':
        this.onEdit(event);
        break;
      case 'remove':
        this.deleteRecord(event);
        break;
    }
  }
  onEdit(event) {
    this.router.navigate(['/pages/catalogue/options/option-set/' + event.data.id]);
  }
}
