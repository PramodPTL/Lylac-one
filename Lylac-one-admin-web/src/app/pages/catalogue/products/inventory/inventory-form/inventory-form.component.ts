import { Component, Input, OnInit } from '@angular/core';
import { UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';

import { StoreService } from '../../../../store-management/services/store.service';
import { StorageService } from '../../../../shared/services/storage.service';
import { ConfigService } from '../../../../shared/services/config.service';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { InventoryService } from '../../services/inventory.service';
import * as moment from 'moment';
import { validators } from '../../../../shared/validation/validators';

@Component({
    selector: 'ngx-inventory-form',
    templateUrl: './inventory-form.component.html',
    styleUrls: ['./inventory-form.component.scss'],
    standalone: false,
})
export class InventoryFormComponent implements OnInit {
  @Input() inventory;
  @Input() _title;
  form: UntypedFormGroup;
  stores = [];
  isSuperadmin = false;
  loader = false;
  languages = [];
  productId;
  prices = [];

  constructor(
    private fb: UntypedFormBuilder,
    private toastr: ToastrService,
    // private router: Router,
    private translate: TranslateService,
    private storeService: StoreService,
    private storageService: StorageService,
    private configService: ConfigService,
    private activatedRoute: ActivatedRoute,
    private inventoryService: InventoryService,
  ) {
  }

  ngOnInit() {
    this.productId = this.activatedRoute.snapshot.paramMap.get('productId');
    this.isSuperadmin = !!this.storageService.getUserRoles()?.isSuperadmin;
    this.createForm();
    if (this.isSuperadmin) {
      // the API answers 10 stores unless asked for more; 200 is its largest page (ADR 0050)
      this.storeService.getListOfStores({ count: 200 })
        .subscribe(res => {
          res.data.forEach((store) => {
            this.stores.push({ value: store.code, label: store.code });
          });
        });
    } else {
      // a store owner works on their own store only; the all-stores list is a superadmin call
      const own = this.storageService.getMerchant();
      this.stores = [{ value: own, label: own }];
    }
    this.loader = true;
    this.configService.getListOfSupportedLanguages(localStorage.getItem('merchant'))
      .subscribe(res => {
        this.languages = [...res];
        this.createForm();
        if (this.inventory.id) {
          this.fillForm();
        }
        this.loader = false;
      });
  }

  private createForm() {
    this.form = this.fb.group({
      available: [false],
      sku: ['', [Validators.required, Validators.pattern(validators.alphanumeric)]],
      dateAvailable: [new Date()],
      store: [this.isSuperadmin ? 'DEFAULT' : this.storageService.getMerchant(), [Validators.required]],
      variant: ['', [Validators.required]],
      productSpecifications: this.fb.group({
        weight: ['', [Validators.pattern(validators.number)]],
        height: ['', [Validators.pattern(validators.number)]],
        width: ['', [Validators.pattern(validators.number)]],
        length: ['', [Validators.pattern(validators.number)]],
      }),
      priceDetails: this.fb.group({
        finalPrice: ['', [Validators.required]],
        discountedPrice: [''],
        startDate: [new Date()],
        endDate: [new Date()],
      }),
    });
  }
  // private createForm() {
  //   this.form = this.fb.group({
  //     store: ['DEFAULT', [Validators.required]],
  //     owner: ['', [Validators.required]],
  //     dateAvailable: [new Date()],
  //     quantity: [0, [Validators.required]]
  //   });
  // }

  fillForm() {
    // this.form.patchValue({
    //   store: this.inventory.store.code,
    //   owner: this.inventory.owner,
    //   dateAvailable: this.inventory.dateAvailable,
    //   quantity: this.inventory.quantity,
    // });
  }


  save() {
    const inventoryObj = this.form.value;
    inventoryObj.dateAvailable =
      inventoryObj.dateAvailable ? moment(inventoryObj.dateAvailable).format('yyyy-MM-DD') : '';
    inventoryObj.prices = [...this.prices];
    inventoryObj.productId = this.productId;
    if (this.inventory.id) {
      inventoryObj.id = this.inventory.id;
      this.inventoryService.updateInventory(this.productId, this.inventory.id, inventoryObj).subscribe((res) => {
        this.toastr.success(this.translate.instant('INVENTORY.INVENTORY_UPDATED'));
      });
    } else {
      this.inventoryService.createInventory(this.productId, inventoryObj).subscribe((res) => {
        this.toastr.success(this.translate.instant('INVENTORY.INVENTORY_CREATED'));
        this.inventory = res;
      });
    }
  }

}
