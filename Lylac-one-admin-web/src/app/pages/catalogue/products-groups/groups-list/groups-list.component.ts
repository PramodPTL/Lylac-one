import { Component, OnInit } from '@angular/core';

import { LocalDataSource } from 'angular2-smart-table';
import { NbDialogService } from '@nebular/theme';
import { TranslateService } from '@ngx-translate/core';
import { ShowcaseDialogComponent } from '../../../shared/components/showcase-dialog/showcase-dialog.component';
import { ProductGroupsService } from '../services/product-groups.service';
import { ActiveButtonComponent } from './active-button.component';
import { StorageService } from '../../../shared/services/storage.service';
import { Router } from '@angular/router';
import { asList } from '../../../shared/utils/as-list';

@Component({
    selector: 'ngx-groups-list',
    templateUrl: './groups-list.component.html',
    styleUrls: ['./groups-list.component.scss'],
    standalone: false,
})
export class GroupsListComponent implements OnInit {
    source: LocalDataSource = new LocalDataSource();
    loadingList = false;
    params = this.loadParams();
    settings = {};

    constructor(
        private dialogService: NbDialogService,
        private translate: TranslateService,
        private productGroupsService: ProductGroupsService,
        private storageService: StorageService,
        private router: Router,
    ) {
    }
    loadParams() {
        return {
            store: this.storageService.getMerchant(),
        };
    }
    ngOnInit() {
        this.getList();
    }

    getList() {
        this.loadingList = true;
        this.productGroupsService.getListOfProductGroups(this.params).subscribe(res => {
            this.source.load(asList(res));
            this.loadingList = false;
        });
        this.setSettings();
        this.translate.onLangChange.subscribe((event) => {
            this.setSettings();
        });
    }

    setSettings() {
        this.settings = {
          noDataMessage: this.translate.instant('COMMON.NO_ITEMS'),
            // mode: 'inline',
            // delete: {
            //   deleteButtonContent: '<i class="nb-trash"></i>',
            //   confirmDelete: true
            // },
            actions: {
                columnTitle: this.translate.instant('ORDER.ACTIONS'),
                add: false,
                edit: false,
                delete: false,
                position: 'right',
                sort: true,
                custom: [
                    { name: 'edit', title: `<i class="nb-edit" title="${this.translate.instant('COMMON.EDIT')}"></i>` },
                    {
                      name: 'remove',
                      title: `<i class="nb-trash" title="${this.translate.instant('COMMON.DELETE')}"></i>`,
                    },
                ],
            },
            pager: { display: false, perPage: Number.MAX_SAFE_INTEGER },
            columns: {
                code: {
                    title: this.translate.instant('COMMON.CODE'),
                    type: 'string',
                    isEditable: false,
                },
                active: {
                    isFilterable: false,
                    title: this.translate.instant('COMMON.ACTIVE'),
                    type: 'custom',
                    renderComponent: ActiveButtonComponent,
                    componentInitFunction: (instance, cell) => {
                      instance.value = cell.getValue();
                      instance.rowData = cell.getRow().getData();
                    },
                    defaultValue: false,
                    isEditable: true,
                    editor: {
                        type: 'checkbox',
                    },
                },
            },
        };
    }

    onSelectStore(e) {
        console.log(e);
        this.params['store'] = e;
        this.getList();
    }
    deleteRecord(event) {
        console.log(event);
        if (event.action == 'remove') {
            this.dialogService.open(ShowcaseDialogComponent, {})
                .onClose.subscribe(res => {
                    if (res) {
                        // event.confirm.resolve();
                        this.productGroupsService.removeProductGroup(event.data.code, this.params)
                            .subscribe(result => {
                                this.getList();
                            });
                    } else {
                        event.confirm.reject();
                    }
                });
        } else {
            localStorage.setItem('groupData', JSON.stringify(event.data));
            this.router.navigate(['/pages/catalogue/products-groups/create-products-group/' + event.data.code]);
        }
    }

}
