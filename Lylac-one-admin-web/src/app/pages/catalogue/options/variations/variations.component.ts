import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { VariationService } from '../services/variation.service';
// import { OptionService } from '../services/option.service';
import { LocalDataSource } from 'angular2-smart-table';
import { TranslateService } from '@ngx-translate/core';
import { NbDialogService } from '@nebular/theme';
import { ToastrService } from 'ngx-toastr';
import { asList } from '../../../shared/utils/as-list';
@Component({
    selector: 'ngx-variations-list',
    templateUrl: './variations.component.html',
    styleUrls: ['./variations.component.scss'],
    standalone: false,
})
export class VariationsListComponent implements OnInit {
  source: LocalDataSource = new LocalDataSource();
  loadingList = false;
  settings = {};

  constructor(
    private variationService: VariationService,
    private translate: TranslateService,
    private router: Router,
    private dialogService: NbDialogService,
    private toastr: ToastrService,

  ) {
  }

  ngOnInit() {
    // this.setSettings();
    this.getList();
  }

  getList() {

    this.loadingList = true;
    this.variationService.getListOfVariations().subscribe((res) => {
      this.source.load(asList(res?.items));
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
          // {
          //   name: 'delete',
          //   title: '<i class="nb-info"></i>'
          // }
        ],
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
            if (data != null) {
              const value = data.map(a => a.name).join(', ');
              return value;
            }
          },
        },
        // productTypes: {
        //   title: this.translate.instant('COMPONENTS.PRODUCT_TYPES'),
        //   type: 'string',
        //   filter: false,
        //   valuePrepareFunction: (data) => {
        //     if (data != null) {
        //       let value = data.map(a => a.name).join(", ");
        //       return value;
        //     }
        //   }
        // }
      },
    };
  }

  deleteRecord(event) {
    //console.log(event);
    // this.dialogService.open(ShowcaseDialogComponent, {})
    //   .onClose.subscribe(res => {
    //     if (res) {
    //       // event.confirm.resolve();
    //       this.optionService.deleteOptionSet(event.data.id)
    //         .subscribe(result => {
    //           this.toastr.success(this.translate.instant('OPTION.SET_OPTION_REMOVED'));
    //           this.getList();
    //         });
    //     } else {
    //       //TODO generic error page
    //       // event.confirm.reject();
    //     }
    //   });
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
    // this.router.navigate(['/pages/catalogue/options/option-set/' + event.data.id]);
  }
}
