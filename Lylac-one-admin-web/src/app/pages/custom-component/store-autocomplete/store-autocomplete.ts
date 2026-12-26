import { Component, OnInit, Output, EventEmitter } from '@angular/core';
import { StoreService } from '../../store-management/services/store.service';
import { TranslateService } from '@ngx-translate/core';
import { StorageService } from '../../shared/services/storage.service';
import { asList } from '../../shared/utils/as-list';

@Component({
    selector: 'ngx-store-autocomplete',
    templateUrl: './store-autocomplete.html',
    styleUrls: ['./store-autocomplete.scss'],
    standalone: false,
})
export class storeAutoCompleteComponent implements OnInit {


    @Output() onStore: EventEmitter<any> = new EventEmitter();
    public merchant: any = '';
    public _stores = [];
    private label;
    // the store switcher (and its all-stores API call) is for superadmins only
    public isSuperadmin = false;

    constructor(
        private storeService: StoreService,
        private translate: TranslateService,
        private storageService: StorageService) { }

    ngOnInit() {
        this.isSuperadmin = !!this.storageService.getUserRoles()?.isSuperadmin;
    }

    searchStore() {
        if (!this.isSuperadmin) {
            return;
        }
        this.storeService.getListOfStores({ code: 'DEFAULT' })
            .subscribe(res => {
                const storeData = [];
                asList(res?.data).forEach((store) => {
                    storeData.push(store.code);
                });
                this._stores = storeData;
            });
    }
    /** The control also reports "nothing chosen" when it loads; the lists would then ask for a store "null". */
    onSelectStore(event) {
        if (event) {
            this.onStore.emit(event);
        }
    }

    //   onValueChange(value) {
    //     // console.log(value)
    //     this.onInputChange.emit(value);
    //   }




}
