import { Component, OnInit } from '@angular/core';
import { UntypedFormBuilder, UntypedFormGroup, Validators, FormControl } from '@angular/forms';

import { ProductGroupsService } from '../services/product-groups.service';
import { Router, ActivatedRoute } from '@angular/router';

import { StorageService } from '../../../shared/services/storage.service';
import { validators } from '../../../shared/validation/validators';
import { TranslateService } from '@ngx-translate/core';

import { ProductService } from '../../products/services/product.service';

@Component({
    selector: 'ngx-product-group-form',
    templateUrl: './product-group-form.component.html',
    styleUrls: ['./product-group-form.component.scss'],
    standalone: false,
})
export class ProductGroupFormComponent implements OnInit {
  form: UntypedFormGroup;
  isCodeUnique = true;
  uniqueCode: string;
  loading: boolean = false;
  selectedItems = [];
  dropdownSettings = {};
  perPage = 50;
  params = this.loadParams();
  itemsParams = this.loadItemsParams();
  products: Array<any> = [];
  // nb-select updates the form control before it emits selectedChange, so the previous selection is kept here.
  private previousSelection: Array<any> = [];
  constructor(
    private fb: UntypedFormBuilder,
    private productGroupsService: ProductGroupsService,
    private router: Router,
    private activatedRoute: ActivatedRoute,
    private storageService: StorageService,
    private productService: ProductService,
    private translate: TranslateService,
  ) {
    this.uniqueCode = this.activatedRoute.snapshot.paramMap.get('code');
    if (this.uniqueCode) {
      this.getProductByCode();
    }
    this.dropdownSettings = {
      singleSelection: false,
      idField: 'id',
      textField: 'name',
      enableCheckAll: false,
      searchPlaceholderText: this.translate.instant('COMMON.SEARCH'),
      // unSelectAllText: 'UnSelect All',
      itemsShowLimit: 7,
      allowSearchFilter: true,
      allowRemoteDataSearch: true,

    };
  }
  loadParams() {
    return {
      store: this.storageService.getMerchant(),
      lang: this.storageService.getLanguage(),
      count: this.perPage,
      page: 0,
    };
  }

  loadItemsParams() {
    return {
      store: this.storageService.getMerchant(),
      lang: this.storageService.getLanguage(),
    };
  }

  ngOnInit() {
    this.createForm();
  }

  getProductList() {
    this.productService.getListOfProducts(this.params)
      .subscribe(res => {
        let temp = [];
        res.products.map((value) => {
          temp.push({ 'id': value.id, 'name': value.description.name });
        });
        // Keep the selected products in the option list so nb-select does not drop them from the selection.
        this.selectedItems.forEach((selected) => {
          if (!temp.some((option) => option.id === selected.id)) {
            temp.push(selected);
          }
        });
        this.products = temp;
      });
  }
  getProductByCode() {
    this.productGroupsService.getProductsByGroup(this.uniqueCode, this.itemsParams)
      .subscribe(res => {
        let temp = [];
        res.products.map((value) => {
          temp.push({ 'id': value.id, 'name': value.description.name });
        });
        this.selectedItems = temp;

        this.getProductList();
        this.createForm();

        this.fillForm();
      });
  }

  onFilterChange(e) {
    if (e.length > 3) {
      this.params['name'] = e;
      this.getProductList();
    }
    if (e === '') {
      this.params = this.loadParams();
      this.getProductList();
    }
  }

  get code() {
    return this.form.get('code');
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

  private createForm() {
    this.form = this.fb.group({
      code: ['', [Validators.required, Validators.pattern(validators.alphanumericwithhyphen)]],
      active: [true],
      product: [this.selectedItems],
    });
    this.previousSelection = [...this.selectedItems];
  }
  private fillForm() {
    let data = JSON.parse(localStorage.getItem('groupData'));
    this.form.patchValue({
      code: data.code,
      active: data.active,
    });

  }
  checkCode(event) {
    // const code = event.target.value.trim();
    // this.productGroupsService.checkGroupCode(code)
    //   .subscribe(res => {
    //     this.isCodeUnique = !(res.exists && (this.option.code !== code));
    //   });
  }

  save() {
    this.productGroupsService.createProductGroup(this.form.value).subscribe(res => {
      this.router.navigate(['pages/catalogue/products-groups/groups-list']);
    });
  }
  update() {
    this.productGroupsService.updateGroupActiveValue(this.form.value)
      .subscribe(res => {
        this.router.navigate(['pages/catalogue/products-groups/groups-list']);
      });
  }
  goToback() {
    this.router.navigate(['pages/catalogue/products-groups/groups-list']);
  }

  onItemSelect(item: any) {
    this.addProductToGroup(item.id, this.uniqueCode);
    // this.loading = true;
  }
  onItemDeSelect(item: any) {
    this.removeProductFromGroup(item.id, this.uniqueCode);
  }
  addProductToGroup(productId, groupCode) {
    this.loading = true;
    this.productGroupsService.addProductToGroup(productId, groupCode)
      .subscribe(res => {
        this.loading = false;
      });
  }

  removeProductFromGroup(productId, groupCode) {
    this.loading = true;
    this.productGroupsService.removeProductFromGroup(productId, groupCode)
      .subscribe(res => {
        this.loading = false;
      });
  }

}
