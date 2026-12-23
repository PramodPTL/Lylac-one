import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';

import { CategoryService } from '../../categories/services/category.service';
import { ProductService } from '../services/product.service';
import { TranslateService } from '@ngx-translate/core';
import { StorageService } from '../../../shared/services/storage.service';
import { forkJoin } from 'rxjs';
import { Location } from '@angular/common';
import { asList } from '../../../shared/utils/as-list';

@Component({
    selector: 'ngx-product-to-category',
    templateUrl: './product-to-category.component.html',
    styleUrls: ['./product-to-category.component.scss'],
    standalone: false,
})
export class ProductToCategoryComponent implements OnInit {

    id: any;
    loaded = false;
    loading = false;

    perPage = 50;//ideally display all category
    currentPage = 1;

    dropdownList = [];
    categories = [];
    selectedItems = [];
    dropdownSettings = {};
    categoryLoading = false;
    filteredCategories = [];

    params = this.loadParams();
    // nb-select updates the model before it emits selectedChange, so the previous selection is kept here.
    private previousSelection: Array<any> = [];
    constructor(
        private translate: TranslateService,
        private categoryService: CategoryService,
        private storageService: StorageService,
        private productService: ProductService,
        private location: Location,
        private router: Router,
    ) {
        this.dropdownSettings = {
            singleSelection: false,
            idField: 'id',
            textField: 'name',
            enableCheckAll: false,
            searchPlaceholderText: 'Search by code',
            // unSelectAllText: 'UnSelect All',
            itemsShowLimit: 10,
            allowSearchFilter: true,
            allowRemoteDataSearch: true,

        };
    }
    loadParams() {
        return {
            count: this.perPage,
            page: 0,
            lang: localStorage.getItem('lang'),
        };
    }
    ngOnInit() {
        this.id = this.productService.getProductIdRoute(this.router,this.location);

        this.load();

        //specify add image url to image component
        const el = document.getElementById('tabs');
        el?.scrollIntoView();
    }

    compareById(a: any, b: any): boolean {
        return a && b ? a.id === b.id : a === b;
    }

    // nb-select emits the whole selection; translate it into the per-item select/deselect calls
    // that ng-multiselect-dropdown used to emit.
    onSelectionChange(selection: Array<any>) {
        const current = selection || [];
        const previous = this.previousSelection;
        this.previousSelection = [...current];
        current
            .filter((item) => !previous.some((prev) => prev.id === item.id))
            .forEach((item) => this.onItemSelect(item));
        previous
            .filter((prev) => !current.some((item) => item.id === prev.id))
            .forEach((item) => this.onItemDeSelect(item));
    }

    private load() {
        this.loading = true;

        const p$ = this.categoryService.getCategoryByProductId(this.id);
        const c$ = this.categoryService.getListOfCategories(this.params);

        forkJoin([p$, c$])
            .subscribe(([p$, c$]) => {
                asList(p$?.categories).forEach((data) => {
                    this.selectedItems.push({ id: data.id, name: data.code });
                });
                asList(c$?.categories).forEach((value) => {
                    this.getChildren(value);

                });
                // Keep the selected categories in the option list so nb-select does not drop them from the selection.
                this.selectedItems.forEach((selected) => {
                    if (!this.categories.some((option) => option.id === selected.id)) {
                        this.categories.push(selected);
                    }
                });
                this.previousSelection = [...this.selectedItems];
                this.loading = false;
        });

    }



    getChildren(node) {

        if (node.children && node.children.length !== 0) {
            this.categories.push({ id: node.id, name: node.description.name });
            node.children.forEach((el) => {
                this.getChildren(el);
            });
        } else {
            this.categories.push({ id: node.id, name: node.description.name });
        }
    }

    onFilterChange(e) {
        //console.log(e);
        if (e.length > 2) {
            this.params['name'] = e;
            this.categoryService.filterCategory(this.params).subscribe(res => {
            }, error => {

            },
        );
            // this.getList();
        }
    }

    onItemSelect(item: any) {
        this.addProductToCategory(this.id, item.id);
    }
    onItemDeSelect(item: any) {
        this.removeProductFromCategory(this.id, item.id);
    }
    addProductToCategory(productId, groupCode) {
        this.productService.addProductToCategory(productId, groupCode)
            .subscribe(res => {
                this.load();
        });
    }

    removeProductFromCategory(productId, groupCode) {
        this.productService.removeProductFromCategory(productId, groupCode)
            .subscribe(res => {
                this.load();
        });
    }


}
