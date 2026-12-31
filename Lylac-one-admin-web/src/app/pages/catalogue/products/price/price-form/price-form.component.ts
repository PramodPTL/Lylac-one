import { Component, OnInit } from '@angular/core';
import { AbstractControl, FormBuilder, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { finalize, switchMap } from 'rxjs/operators';

import { ChosenStoreService } from '../../../../shared/services/chosen-store.service';
import { ProductService } from '../../services/product.service';

const isSet = (value: unknown): boolean => value !== null && value !== undefined && value !== '';

/** The sale fields depend on each other and on the regular price. */
export const saleRules = (form: AbstractControl): ValidationErrors | null => {
  const { price, discountedPrice, discountStartDate, discountEndDate } = form.value;
  if (!isSet(discountedPrice)) {
    return null;
  }
  if (Number(discountedPrice) >= Number(price)) {
    return { saleTooHigh: true };
  }
  if (discountStartDate && !discountEndDate) {
    return { endRequired: true };
  }
  if (discountStartDate && discountEndDate <= discountStartDate) {
    return { endBeforeStart: true };
  }
  return null;
};

/** The product's default price: its regular price and an optional sale price with dates. */
@Component({
  selector: 'ngx-price-form',
  templateUrl: './price-form.component.html',
  styleUrls: ['./price-form.component.scss'],
  standalone: false,
})
export class PriceFormComponent implements OnInit {
  readonly form = this.fb.group(
    {
      price: [null as number | null, [Validators.required, Validators.min(0.01)]],
      discountedPrice: [null as number | null, [Validators.min(0.01)]],
      discountStartDate: [''],
      discountEndDate: [''],
    },
    { validators: saleRules },
  );
  loading = true;
  saving = false;
  productId = '';
  productName = '';
  /** The platform admin may be working on another pharmacy; its SKUs can be in their own store too. */
  private store: string;
  private sku = '';
  private price: any;

  constructor(
    private activatedRoute: ActivatedRoute,
    private fb: FormBuilder,
    private toastr: ToastrService,
    private translate: TranslateService,
    private productService: ProductService,
    private chosenStore: ChosenStoreService,
  ) {}

  /** False until the stored price is loaded, so a failed load cannot be saved over it. */
  get loaded(): boolean {
    return !!this.price;
  }

  ngOnInit() {
    this.productId = this.activatedRoute.snapshot.paramMap.get('productId');
    this.store = this.chosenStore.of(this.activatedRoute.snapshot.queryParamMap);
    this.load();
  }

  load() {
    this.loading = true;
    this.productService
      .getProductById(this.productId, this.store)
      .pipe(
        switchMap((product) => {
          this.sku = product.sku;
          this.productName = product.description?.name || product.sku;
          return this.productService.getPrices(this.sku, this.store);
        }),
        finalize(() => (this.loading = false)),
      )
      .subscribe({
        next: (prices) => this.show(prices),
        error: () => this.toastr.error(this.translate.instant('SALE_PRICE.LOAD_FAILED')),
      });
  }

  save() {
    this.form.markAllAsTouched();
    if (!this.loaded || this.saving || this.form.invalid) {
      return;
    }
    const value = this.form.getRawValue();
    const onSale = isSet(value.discountedPrice);
    // Descriptions come in one field for the request's language and one for the others.
    const descriptions = [this.price.description, ...(this.price.descriptions || [])].filter(Boolean);
    this.saving = true;
    this.productService
      .updatePrice(this.sku, this.price.inventoryId, this.price.id, {
        price: value.price,
        discountedPrice: onSale ? value.discountedPrice : null,
        discountStartDate: (onSale && value.discountStartDate) || null,
        discountEndDate: (onSale && value.discountEndDate) || null,
        defaultPrice: true,
        descriptions,
      }, this.store)
      .pipe(finalize(() => (this.saving = false)))
      .subscribe({
        next: () => {
          if (!onSale) {
            this.form.patchValue({ discountStartDate: '', discountEndDate: '' });
          }
          this.toastr.success(this.translate.instant('SALE_PRICE.SAVED'));
        },
        error: () => this.toastr.error(this.translate.instant('SALE_PRICE.SAVE_FAILED')),
      });
  }

  private show(prices: any[]) {
    this.price = prices.find((price) => price.defaultPrice);
    if (!this.price) {
      this.toastr.error(this.translate.instant('SALE_PRICE.LOAD_FAILED'));
      return;
    }
    this.form.patchValue({
      price: this.price.price,
      discountedPrice: this.price.discountedPrice ?? null,
      discountStartDate: this.price.discountStartDate || '',
      discountEndDate: this.price.discountEndDate || '',
    });
  }
}
