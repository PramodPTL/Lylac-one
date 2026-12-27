import { Component, EventEmitter, Input, OnDestroy, OnInit, Output } from '@angular/core';
import { AbstractControl, FormBuilder, ValidationErrors, Validators } from '@angular/forms';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { concat, defer, forkJoin, Observable, of, Subscription } from 'rxjs';
import { catchError, map, switchMap, tap, toArray } from 'rxjs/operators';

import { ConfigService } from '../../../shared/services/config.service';
import { ManufactureService } from '../../../shared/services/manufacture.service';
import { StorageService } from '../../../shared/services/storage.service';
import { asList } from '../../../shared/utils/as-list';
import { categoryOptions } from '../../../shared/utils/category-tree';
import { slugify } from '../../../shared/utils/slugifying';
import { validators } from '../../../shared/validation/validators';
import { BrandService } from '../../brands/services/brand.service';
import { CategoryService } from '../../categories/services/category.service';
import { PharmacyDetails, toPharmacyBody, toPharmacyForm } from '../product-pharmacy/pharmacy-details';
import { ProductImageService } from '../services/product-image.service';
import { ProductService } from '../services/product.service';

const NEW_BRAND = '+';
/** The API's limit for one file. */
const MAX_IMAGE = 4 * 1024 * 1024;
const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/webp', 'image/gif'];

type Part = 'BRAND' | 'PRODUCT' | 'CATEGORY' | 'DISCOUNT' | 'PHARMACY' | 'IMAGE';

const rules = (form: AbstractControl): ValidationErrors | null => {
  const { price, discountedPrice, brand, brandName } = form.getRawValue();
  const errors = {
    ...(discountedPrice && Number(discountedPrice) >= Number(price) ? { discount: true } : {}),
    ...(brand === NEW_BRAND && !brandName.trim() ? { brandName: true } : {}),
  };
  return Object.keys(errors).length ? errors : null;
};

/**
 * The daily fields of a product. Saving takes several calls, so every part is saved on its own: what was
 * saved is not sent again, and a second try never makes a second product.
 */
@Component({
  selector: 'ngx-product-editor',
  templateUrl: './product-editor.component.html',
  styleUrls: ['./product-editor.component.scss'],
  standalone: false,
})
export class ProductEditorComponent implements OnInit, OnDestroy {
  /** Empty for a new product. */
  @Input() productId: number | null;
  /** Only when it is not the signed-in store (platform admin). */
  @Input() store: string;
  @Output() saved = new EventEmitter<void>();
  @Output() cancelled = new EventEmitter<void>();

  readonly newBrand = NEW_BRAND;
  readonly form = this.fb.nonNullable.group({
    name: ['', [Validators.required, Validators.pattern(/\S/)]],
    sku: ['', [Validators.required, Validators.pattern(validators.sku)]],
    brand: ['', Validators.required],
    brandName: [''],
    category: [''],
    price: [null as number | null, [Validators.required, Validators.min(0.01)]],
    discountedPrice: [null as number | null, Validators.min(0.01)],
    quantity: [0 as number | null, [Validators.required, Validators.pattern(validators.number)]],
    visible: [true],
    prescription: [''],
    schedule: [''],
    image: [null as File | null],
  }, { validators: rules });

  brands: { value: string; label: string }[] = [];
  categories: { value: string; label: string }[] = [];
  schedules: string[] = [];
  /** The product as the API has it; null while it is new. */
  product: any = null;
  otherCategories = '';
  discountHasDates = false;
  imageUrl = '';
  imageError = '';

  loading = true;
  failed = false;
  saving = false;
  failedParts: Part[] = [];
  /** Something was saved, so the list behind is out of date even if the rest failed. */
  stored = false;
  /** The API cannot take saved pharmacy details back. */
  pharmacySaved = false;

  private languages: string[] = [];
  private subs = new Subscription();

  constructor(
    private fb: FormBuilder,
    private products: ProductService,
    private images: ProductImageService,
    private categoryService: CategoryService,
    private brandService: BrandService,
    private manufacturers: ManufactureService,
    private config: ConfigService,
    private storage: StorageService,
    private translate: TranslateService,
    private toastr: ToastrService,
  ) { }

  /** ADR 0043: only a product saved as "no prescription", without a schedule or with OTC, may be promoted. */
  get promotable(): boolean {
    const { prescription, schedule } = this.form.getRawValue();
    return prescription === 'no' && (!schedule || schedule === 'OTC');
  }

  /** The number a retry works on, once the product exists. */
  get id(): number | null {
    return this.product?.id ?? null;
  }

  /** The full editor and its pages work in the signed-in store only. */
  get hasFullEditor(): boolean {
    return !this.store || this.store === this.storage.getMerchant();
  }

  ngOnInit() {
    this.load();
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
    this.dropPreview();
  }

  load() {
    this.loading = true;
    this.failed = false;
    const store = this.store || this.storage.getMerchant();
    const query = { lang: this.storage.getLanguage(), store, count: 200, page: 0 };
    this.subs.add(forkJoin([
      this.manufacturers.getManufacturers(this.store),
      this.categoryService.getListOfCategories(query),
      this.config.getListOfSupportedLanguages(store),
      this.products.getDrugSchedules(this.store),
      this.productId ? this.read(this.productId) : of(null),
    ]).subscribe({
      next: ([brands, categories, languages, schedules, details]) => {
        this.brands = asList<any>(brands)
          .map(brand => ({ value: brand.code, label: brand.description?.name || brand.code }))
          .sort((a, b) => a.label.localeCompare(b.label));
        this.categories = categoryOptions(categories?.categories);
        this.languages = asList<any>(languages).map(language => language.code);
        if (!this.languages.length) {
          this.languages = [query.lang];
        }
        this.schedules = asList<string>(schedules);
        if (details) {
          this.fill(details);
        } else if (!this.brands.length) {
          this.form.controls.brand.setValue(NEW_BRAND);
        }
        this.loading = false;
      },
      error: () => {
        this.loading = false;
        this.failed = true;
      },
    }));
  }

  wrong(name: keyof ProductEditorComponent['form']['controls']): boolean {
    const control = this.form.controls[name];
    return control.touched && control.invalid;
  }

  checkSku() {
    const control = this.form.controls.sku;
    if (this.id || control.invalid) {
      return;
    }
    const sku = control.value;
    this.subs.add(this.products.checkProductSku(sku, this.store).subscribe({
      next: answer => {
        if (answer?.exists && control.value === sku) {
          control.setErrors({ taken: true });
          control.markAsTouched();
        }
      },
      // the save itself is refused then
      error: () => { },
    }));
  }

  pickImage(input: HTMLInputElement) {
    const file = input.files?.[0];
    input.value = '';
    if (!file) {
      return;
    }
    this.imageError = !IMAGE_TYPES.includes(file.type) ? 'IMAGE_TYPE' : file.size > MAX_IMAGE ? 'IMAGE_BIG' : '';
    if (this.imageError) {
      return;
    }
    this.dropPreview();
    this.imageUrl = URL.createObjectURL(file);
    this.form.controls.image.setValue(file);
    this.form.controls.image.markAsDirty();
  }

  scheduleLabel(code: string): string {
    return code === 'OTC'
      ? this.translate.instant('PRODUCT_PHARMACY.SCHEDULE_OTC')
      : this.translate.instant('PRODUCT_PHARMACY.SCHEDULE_CODE', { code });
  }

  save() {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving) {
      return;
    }
    this.saving = true;
    this.failedParts = [];
    const attempts = this.parts().map(([part, run]) => this.attempt(part, run));
    this.subs.add(concat(...attempts).pipe(toArray()).subscribe(() => {
      this.saving = false;
      if (!this.failedParts.length) {
        this.toastr.success(this.translate.instant('PRODUCT_EDITOR.SAVED', { name: this.form.controls.name.value }));
        this.saved.emit();
      }
    }));
  }

  /** The calls this save needs, in order. Fields that were saved before are no longer dirty. */
  private parts(): [Part, () => Observable<unknown>][] {
    const changed = (...names: (keyof ProductEditorComponent['form']['controls'])[]) =>
      names.some(name => this.form.controls[name].dirty);
    const value = this.form.getRawValue();
    const newBrand = value.brand === NEW_BRAND;
    const oldCategory = this.product?.categories?.[0]?.id;
    const list: [Part, () => Observable<unknown>, boolean][] = [
      ['BRAND', () => this.saveBrand(), newBrand],
      ['PRODUCT', () => this.saveProduct(), !this.id || newBrand
        || changed('name', 'brand', 'category', 'price', 'quantity', 'visible')],
      // the product call only adds a category
      ['CATEGORY', () => this.products.removeProductFromCategory(this.id, oldCategory, this.store)
        .pipe(tap(() => this.categorySaved())),
        !!oldCategory && `${oldCategory}` !== value.category && changed('category')],
      ['DISCOUNT', () => this.saveDiscount(), changed('discountedPrice') && !!(value.discountedPrice || this.id)],
      ['PHARMACY', () => this.savePharmacy(), changed('prescription', 'schedule') && !!value.prescription],
      ['IMAGE', () => this.saveImage(), !!value.image],
    ];
    return list.filter(([, , needed]) => needed).map(([part, run]) => [part, run]);
  }

  /** One part; after a failed brand or product the rest has nothing to work on. */
  private attempt(part: Part, run: () => Observable<unknown>): Observable<unknown> {
    return defer(() => {
      if (this.failedParts.some(failed => failed === 'BRAND' || failed === 'PRODUCT')) {
        return of(null);
      }
      return run().pipe(tap(() => this.stored = true), catchError(() => {
        this.failedParts = [...this.failedParts, part];
        return of(null);
      }));
    });
  }

  private saveBrand(): Observable<unknown> {
    const name = this.form.controls.brandName.value.trim();
    const code = slugify(name);
    const same = this.brands.find(brand => brand.value === code || brand.label.toLowerCase() === name.toLowerCase());
    const create = same ? of(null) : this.brandService.createBrand({
      code, order: 0,
      descriptions: this.languages.map(language => ({ language, name, friendlyUrl: code, title: name })),
    }, this.store);
    return create.pipe(tap(() => {
      const brand = same || { value: code, label: name };
      this.brands = same ? this.brands : [...this.brands, brand];
      this.form.patchValue({ brand: brand.value, brandName: '' });
      this.form.controls.brand.markAsDirty();
    }));
  }

  /** An open form may be older than the last order: what was not changed here is read again first. */
  private saveProduct(): Observable<unknown> {
    if (!this.id) {
      const sku = this.form.controls.sku;
      return this.products.checkProductSku(sku.value, this.store).pipe(
        switchMap(answer => {
          if (answer?.exists) {
            sku.setErrors({ taken: true });
            throw new Error('sku taken');
          }
          return this.products.createProduct(this.toProduct(null), this.store);
        }),
        tap(answer => {
          this.product = { id: answer.id };
          sku.disable();
          this.fieldsSaved();
          this.categorySaved();
        }));
    }
    return forkJoin([this.products.getProductDefinitionById(this.id, this.store), this.defaultPrice()]).pipe(
      switchMap(([fresh, price]) =>
        this.products.updateProduct(this.id, this.toProduct(fresh, price?.price), this.store)),
      tap(() => {
        this.fieldsSaved();
        if (!this.product.categories?.length) {
          this.categorySaved();
        }
      }),
    );
  }

  private toProduct(fresh: any, regular?: number) {
    const value = this.form.getRawValue();
    const mine = this.form.controls;
    const name = value.name.trim();
    const pick = <T>(control: AbstractControl, typed: T, stored: T): T => !fresh || control.dirty ? typed : stored;
    return {
      ...(fresh ? {
        shipeable: fresh.shipeable, virtual: fresh.virtual, canBePurchased: fresh.canBePurchased,
        dateAvailable: fresh.dateAvailable, type: fresh.type?.code,
      } : {}),
      sku: value.sku,
      identifier: value.sku,
      sortOrder: fresh?.sortOrder ?? 0,
      visible: pick(mine.visible, value.visible, fresh?.visible),
      manufacturer: pick(mine.brand, value.brand, fresh?.manufacturer?.code),
      price: pick(mine.price, Number(value.price), regular ?? Number(value.price)),
      quantity: pick(mine.quantity, Number(value.quantity), fresh?.inventory?.quantity ?? 0),
      categories: value.category && (!fresh || mine.category.dirty) ? [{ id: Number(value.category) }] : [],
      descriptions: this.descriptions(fresh, name),
    };
  }

  /** The API keeps only the languages it is sent, so all of them go back. */
  private descriptions(fresh: any, name: string): any[] {
    const stored = asList<any>(fresh?.descriptions);
    if (!stored.length) {
      const url = slugify(name);
      return this.languages.map(language => ({ language, name, friendlyUrl: url, title: name, description: '' }));
    }
    const shown = this.shownDescription(stored);
    return stored.map(one => one === shown && this.form.controls.name.dirty ? { ...one, name } : one);
  }

  private shownDescription(list: any[]): any {
    return list.find(one => one.language === this.storage.getLanguage()) || list[0];
  }

  private saveDiscount(): Observable<unknown> {
    const discount = this.form.controls.discountedPrice.value || null;
    return this.defaultPrice().pipe(
      switchMap(price => {
        if (!price) {
          throw new Error('no price');
        }
        return this.products.updatePrice(this.form.controls.sku.value, price.inventoryId, price.id, {
          price: price.price,
          discountedPrice: discount,
          discountStartDate: discount ? price.discountStartDate : null,
          discountEndDate: discount ? price.discountEndDate : null,
          defaultPrice: true,
          descriptions: [price.description, ...asList(price.descriptions)].filter(Boolean),
        }, this.store);
      }),
      tap(() => this.form.controls.discountedPrice.markAsPristine()),
    );
  }

  private defaultPrice(sku = this.form.controls.sku.value): Observable<any> {
    return this.products.getPrices(sku, this.store)
      .pipe(map(prices => asList<any>(prices).find(price => price.defaultPrice)));
  }

  /** The API replaces all pharmacy details, so the ones not shown here are read and sent back. */
  private savePharmacy(): Observable<unknown> {
    const { prescription, schedule } = this.form.getRawValue();
    return this.products.getPharmacyDetails(this.id, this.store).pipe(
      switchMap(details => this.products.savePharmacyDetails(this.id, toPharmacyBody({
        ...toPharmacyForm(details), prescriptionRequired: prescription === 'yes', drugSchedule: schedule,
      }), this.store)),
      tap(() => {
        this.pharmacySaved = true;
        this.form.controls.prescription.markAsPristine();
        this.form.controls.schedule.markAsPristine();
      }),
    );
  }

  private saveImage(): Observable<unknown> {
    const file = this.form.controls.image.value;
    const body = new FormData();
    body.append('file', file, file.name);
    return this.images.createImage(this.id, body, this.store)
      .pipe(tap(() => this.form.controls.image.reset(null)));
  }

  private fieldsSaved() {
    const { name, brand, price, quantity, visible } = this.form.controls;
    [name, brand, price, quantity, visible].forEach(control => control.markAsPristine());
  }

  private categorySaved() {
    const { category } = this.form.controls;
    const others = (this.product.categories || []).slice(1);
    this.product.categories = category.value ? [{ id: Number(category.value) }, ...others] : others;
    category.markAsPristine();
  }

  private read(id: number): Observable<[any, any, PharmacyDetails]> {
    return this.products.getProductDefinitionById(id, this.store).pipe(
      switchMap(product => forkJoin([
        of(product),
        this.defaultPrice(product.sku),
        this.products.getPharmacyDetails(id, this.store),
      ])));
  }

  private fill([product, price, pharmacy]: [any, any, PharmacyDetails]) {
    this.product = product;
    this.pharmacySaved = !!pharmacy?.saved;
    if (product.manufacturer && !this.brands.some(brand => brand.value === product.manufacturer.code)) {
      this.brands.push({ value: product.manufacturer.code, label: product.manufacturer.description?.name });
    }
    const [first, ...others] = asList<any>(product.categories);
    this.otherCategories = others.map(category => category.description?.name || category.code).join(', ');
    this.discountHasDates = !!(price?.discountStartDate || price?.discountEndDate);
    this.imageUrl = asList<any>(product.images)[0]?.imageUrl || '';
    this.form.reset({
      name: this.shownDescription(asList(product.descriptions))?.name || product.description?.name || '',
      sku: product.sku,
      brand: product.manufacturer?.code || '',
      category: first ? `${first.id}` : '',
      price: price?.price ?? null,
      discountedPrice: price?.discountedPrice ?? null,
      quantity: product.inventory?.quantity ?? 0,
      visible: product.visible,
      prescription: !pharmacy?.saved ? '' : pharmacy.prescriptionRequired ? 'yes' : 'no',
      schedule: pharmacy?.drugSchedule || '',
    });
    this.form.controls.sku.disable();
  }

  private dropPreview() {
    if (this.imageUrl.startsWith('blob:')) {
      URL.revokeObjectURL(this.imageUrl);
    }
  }
}
