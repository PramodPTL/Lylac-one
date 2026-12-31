import { Component, Input, OnInit } from '@angular/core';
import {
  AbstractControl, UntypedFormArray, UntypedFormBuilder, UntypedFormGroup, ValidationErrors, Validators,
} from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { NbDialogService } from '@nebular/theme';
import { TranslateService } from '@ngx-translate/core';
import * as moment from 'moment';
import { ToastrService } from 'ngx-toastr';
import { forkJoin } from 'rxjs';
import { finalize } from 'rxjs/operators';

import { ImageBrowserComponent } from '../../../../@theme/components/image-browser/image-browser.component';
import { buildQuillModules, quillHtmlValueGetter } from '../../../shared/editor/quill-config';
import { ChosenStoreService } from '../../../shared/services/chosen-store.service';
import { ConfigService } from '../../../shared/services/config.service';
import { ManufactureService } from '../../../shared/services/manufacture.service';
import { asList } from '../../../shared/utils/as-list';
import { slugify } from '../../../shared/utils/slugifying';
import { validators } from '../../../shared/validation/validators';
import { regularPrice } from '../price/amount';
import { ProductService } from '../services/product.service';
import { textLanguage } from '../../../shared/utils/languages';

const DATE = 'YYYY-MM-DD';
const TEXTS = ['name', 'friendlyUrl', 'title', 'highlights', 'keyWords', 'metaDescription', 'description'];

/** Every field of a product. The drawer of the product list has the ones a pharmacy needs daily. */
@Component({
  selector: 'ngx-product-form',
  templateUrl: './product-form.component.html',
  styleUrls: ['./product-form.component.scss'],
  standalone: false,
})
export class ProductFormComponent implements OnInit {
  /** The product as the API gives it, or an empty object for a new one. */
  @Input() product: any;

  /** The store the product is in: the platform admin may be working on another pharmacy than their own. */
  readonly store = this.chosenStore.of(this.route.snapshot.queryParamMap);

  form: UntypedFormGroup;
  loading = false;
  failed = false;
  saving = false;
  manufacturers: { value: string; label: string }[] = [];
  productTypes: { value: string; label: string }[] = [];
  languages: any[] = [];
  language = textLanguage();

  readonly sizes = ['width', 'height', 'length', 'weight'];
  readonly tabs = [
    { route: 'images', title: 'COMPONENTS.PRODUCTS_IMAGES' },
    { route: 'category', title: 'PRODUCT_FORM.CATEGORIES' },
    { route: 'options', title: 'COMPONENTS.OPTIONS_CONFIG' },
    { route: 'properties', title: 'PRODUCT_FORM.PROPERTIES' },
  ];
  readonly quillModules = buildQuillModules(insert => this.customButton(insert));
  readonly htmlValueGetter = quillHtmlValueGetter;

  constructor(
    private fb: UntypedFormBuilder,
    private manufactureService: ManufactureService,
    private configService: ConfigService,
    private toastr: ToastrService,
    private productService: ProductService,
    private router: Router,
    private translate: TranslateService,
    private dialogService: NbDialogService,
    private chosenStore: ChosenStoreService,
    private route: ActivatedRoute,
  ) { }

  get descriptions(): UntypedFormArray {
    return this.form.get('descriptions') as UntypedFormArray;
  }

  /** The tab in the address; pictures are shown until one is chosen. */
  /**
   * What the price and the quantity are for (units plan, phase 5): "For 1 STRIP (12 TABLET)", "For 1 BOTTLE
   * (100 ML)". Empty for a product without unit setup, which links to it instead.
   */
  get soldAsText(): string {
    const s = this.product?.soldAs;
    if (!s?.unit) {
      return '';
    }
    if (s.factor > 1) {
      return this.translate.instant('PRODUCT_FORM.SOLD_AS', { unit: s.unit, factor: s.factor, base: s.baseUnit });
    }
    if (s.contentQuantity && s.contentUnit) {
      return this.translate.instant('PRODUCT_FORM.SOLD_AS_CONTENT',
        { unit: s.unit, content: `${+s.contentQuantity} ${s.contentUnit}` });
    }
    return this.translate.instant('PRODUCT_FORM.SOLD_AS_ONE', { unit: s.unit });
  }

  get tab(): string {
    const last = this.router.url.split(/[?#]/)[0].split('/').pop();
    return this.tabs.some(t => t.route === last) ? last : 'images';
  }

  ngOnInit() {
    this.load();
  }

  load() {
    this.loading = true;
    this.failed = false;
    forkJoin([
      this.manufactureService.getManufacturers(this.store),
      this.productService.getProductTypes(this.store),
      this.configService.getListOfSupportedLanguages(this.store),
    ]).pipe(finalize(() => this.loading = false)).subscribe({
      next: ([manufacturers, types, languages]) => {
        this.manufacturers = this.options(manufacturers, this.product.manufacturer);
        this.productTypes = this.options(types?.list, this.product.type);
        this.languages = asList(languages);
        if (!this.languages.some(l => l.code === this.language)) {
          this.language = this.languages[0]?.code;
        }
        this.createForm();
        this.languages.forEach(l => this.descriptions.push(this.descriptionGroup(l.code)));
        if (this.product.id) {
          this.fillForm();
        }
      },
      error: () => this.failed = true,
    });
  }

  wrong(control: AbstractControl): boolean {
    return control.invalid && (control.dirty || control.touched);
  }

  changeName(index: number) {
    const texts = this.descriptions.at(index);
    texts.patchValue({ friendlyUrl: slugify(texts.value.name) });
  }

  checkSku() {
    const sku = this.form.controls.sku;
    const asked = sku.value;
    if (sku.invalid || asked === this.product.sku) {
      return;
    }
    this.productService.checkProductSku(asked, this.store).subscribe({
      next: res => {
        if (res?.exists && sku.value === asked) {
          sku.setErrors({ taken: true });
          sku.markAsTouched();
        }
      },
      // saving still tells when the code is taken
      error: () => { },
    });
  }

  save() {
    this.form.markAllAsTouched();
    if (this.saving) {
      return;
    }
    if (this.form.invalid) {
      const texts = this.descriptions.controls.find(d => d.invalid);
      if (texts && !this.descriptions.controls.some(d => d.invalid && d.value.language === this.language)) {
        this.language = texts.value.language;
      }
      this.toastr.error(this.translate.instant('COMMON.FILL_REQUIRED_FIELDS'));
      return;
    }
    const body = this.body();
    const id = this.product.id;
    this.saving = true;
    (id ? this.productService.updateProduct(id, body, this.store) : this.productService.createProduct(body, this.store))
      .pipe(finalize(() => this.saving = false))
      .subscribe({
        next: () => {
          this.toastr.success(this.translate.instant(id ? 'PRODUCT.PRODUCT_UPDATED' : 'PRODUCT.PRODUCT_CREATED'));
          if (id) {
            this.product = { ...this.product, sku: body.sku };
          } else {
            this.router.navigate(['pages/catalogue/products/products-list']);
          }
        },
        error: err => this.toastr.error(err?.error?.message || this.translate.instant('PRODUCT_EDITOR.NOT_SAVED')),
      });
  }

  private options(rows: any, current: any): { value: string; label: string }[] {
    const options = asList<any>(rows).map(row => ({ value: row.code, label: row.description?.name || row.code }));
    if (current?.code && !options.some(o => o.value === current.code)) {
      options.push({ value: current.code, label: current.description?.name || current.code });
    }
    return options;
  }

  private createForm() {
    this.form = this.fb.group({
      sku: ['', [Validators.required, Validators.pattern(validators.sku)]],
      // a new medicine is published unless the pharmacy switches it off
      visible: [true],
      dateAvailable: [moment().format(DATE), [Validators.required]],
      manufacturer: ['', [Validators.required]],
      type: [''],
      display: [true],
      // no field: the storefront goes by the stock, nothing reads this switch; the stored value is sent back
      canBePurchased: [true],
      timeBound: [false],
      price: ['', [Validators.required, Validators.min(0)]],
      quantity: ['', [Validators.required, Validators.pattern(validators.number)]],
      sortOrder: [0, [Validators.required, Validators.pattern(validators.number)]],
      productSpecifications: this.fb.group({
        weight: [''],
        height: [''],
        width: [''],
        length: [''],
      }),
      descriptions: this.fb.array([]),
    });
  }

  private descriptionGroup(language: string): UntypedFormGroup {
    const notBlank = (control: AbstractControl): ValidationErrors | null =>
      `${control.value ?? ''}`.trim() ? null : { required: true };
    return this.fb.group({
      language: [language],
      name: ['', [notBlank]],
      highlights: [''],
      friendlyUrl: ['', [notBlank]],
      description: [''],
      title: [''],
      keyWords: [''],
      metaDescription: [''],
    });
  }

  private fillForm() {
    const p = this.product;
    const { weight, height, width, length } = p.productSpecifications || {} as any;
    this.form.patchValue({
      sku: p.sku,
      visible: p.visible,
      canBePurchased: p.canBePurchased,
      dateAvailable: p.dateAvailable ? moment(p.dateAvailable).format(DATE) : moment().format(DATE),
      manufacturer: p.manufacturer?.code || '',
      type: p.type?.code || '',
      price: regularPrice(p),
      quantity: p.quantity,
      productSpecifications: { weight, height, width, length },
      sortOrder: p.sortOrder ?? 0,
    });
    this.descriptions.controls.forEach(texts => {
      const stored = asList<any>(p.descriptions).find(d => d.language === texts.value.language);
      if (stored) {
        texts.patchValue(Object.fromEntries(TEXTS.map(key => [key, stored[key] ?? ''])));
      }
    });
  }

  /** What the API gets: a text left empty in one language is taken from the first language that has it. */
  private body(): any {
    const value = this.form.value;
    const first = (key: string) => value.descriptions.map(d => d[key]).find(text => !!text) || '';
    return {
      ...value,
      descriptions: value.descriptions.map(d => ({
        ...d,
        ...Object.fromEntries(TEXTS.map(key => [key, d[key] || first(key)])),
        name: d.name.trim(),
        title: d.title || first('title') || d.name.trim(),
      })),
    };
  }

  private customButton(insert: (url: string) => void) {
    this.dialogService.open(ImageBrowserComponent, {}).onClose.subscribe(name => name && insert(name));
  }
}
