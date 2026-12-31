import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { AbstractControl, FormBuilder, ValidationErrors, Validators } from '@angular/forms';
import { TranslateService } from '@ngx-translate/core';

import { asList } from '../../../shared/utils/as-list';
import { ErpService } from '../../services/erp.service';
import { productDetails } from '../../shared/erp-product-picker.component';

/** A pack is a unit and how many base units it holds: one without the other says nothing. */
const wholePack = (form: AbstractControl): ValidationErrors | null => {
  const { packUnit, packSize } = form.value;
  return !!(packUnit ?? '').trim() === !!packSize ? null : { pack: true };
};

/** A short code made from the name, until the user writes one: "Dolo 650 Tablet" gives DOLO-650-TABLET. */
export const skuFrom = (name: string): string =>
  (name ?? '').toUpperCase().replace(/[^A-Z0-9]+/g, '-').replace(/^-|-$/g, '').slice(0, 40).replace(/-$/, '');

/**
 * Adds a product to the branch, from the Products page and from a purchase bill. The backend checks
 * everything again and never puts the product on the online store. Before it is added, products with
 * nearly the same name or the same barcode are shown, and one of them can be used instead.
 */
@Component({
  selector: 'ngx-erp-product-form',
  templateUrl: './erp-product-form.component.html',
  styleUrls: ['../../shared/erp-add-form.scss'],
  standalone: false,
})
export class ErpProductFormComponent implements OnInit {
  /** What was typed in the search box. */
  @Input() name = '';
  /** The label of the button on a similar product; without it they are only a warning. */
  @Input() canUse = false;
  @Output() saved = new EventEmitter<any>();
  @Output() used = new EventEmitter<any>();
  @Output() cancelled = new EventEmitter<void>();

  readonly schedules = ['OTC', 'G', 'H', 'H1', 'X'];
  readonly details = productDetails;
  readonly form = this.fb.group({
    name: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(100)]],
    sku: ['', [Validators.required, Validators.pattern(/^[A-Za-z0-9._\-/]{1,64}$/)]],
    shopPrice: [null as number, [Validators.required, Validators.min(0.01), Validators.pattern(/^\d+(\.\d{1,2})?$/)]],
    gstRate: [null as number, [Validators.required, Validators.min(0), Validators.max(100)]],
    hsnCode: ['', Validators.pattern(/^(\d{4}|\d{6}|\d{8})$/)],
    baseUnit: ['TABLET', [Validators.required, Validators.pattern(/^\s*[A-Za-z0-9_]{1,20}\s*$/)]],
    packUnit: ['', Validators.pattern(/^\s*[A-Za-z0-9_]{1,20}\s*$/)],
    packSize: [null as number, [Validators.min(2), Validators.pattern(/^\d+$/)]],
    barcode: ['', Validators.maxLength(40)],
    drugSchedule: [''],
    prescriptionRequired: [false],
    composition: ['', Validators.maxLength(500)],
  }, { validators: wholePack });

  saving = false;
  failure = '';
  similar: any[] = [];
  /** The name and barcode the shown warning belongs to: adding the same again goes ahead. */
  private warned: string = null;

  constructor(private fb: FormBuilder, private erp: ErpService, private translate: TranslateService) { }

  get packWrong(): boolean {
    return this.form.hasError('pack') && (this.form.controls.packUnit.touched || this.form.controls.packSize.touched);
  }

  /** The shop price is for one online unit: the pack when one is given, else the base unit (ADR 0051). */
  get priceUnit(): string {
    const pack = (this.form.value.packUnit ?? '').trim();
    return (pack && this.form.value.packSize >= 2 ? pack : (this.form.value.baseUnit ?? '').trim()).toUpperCase();
  }

  get warning(): boolean {
    return !!this.similar.length && this.warned === this.identity;
  }

  private get identity(): string {
    return JSON.stringify([this.form.value.name, this.form.value.barcode]);
  }

  ngOnInit() {
    const name = (this.name ?? '').trim();
    this.form.patchValue({ name, sku: skuFrom(name) });
    this.form.controls.name.valueChanges.subscribe(n => {
      if (this.form.controls.sku.pristine) {
        this.form.controls.sku.setValue(skuFrom(n));
      }
    });
  }

  /** Whether a field should show that it is wrong. */
  wrong(field: string): boolean {
    const control = this.form.get(field);
    return control.invalid && control.touched;
  }

  submit() {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving) {
      return;
    }
    this.failure = '';
    if (this.warned === this.identity) {
      this.save();
      return;
    }
    this.saving = true;
    const identity = this.identity;
    const { name, barcode } = this.form.value;
    this.erp.getQuietly('/catalog/products/similar', { name: name.trim(), barcode: (barcode ?? '').trim() })
      .subscribe(found => {
        this.saving = false;
        this.similar = asList(found);
        this.warned = identity;
        if (!this.similar.length) {
          this.save();
        }
      }, e => this.fail(e));
  }

  private save() {
    this.saving = true;
    const v = this.form.value;
    const text = (s: string) => (s ?? '').trim() || null;
    this.erp.postQuietly('/catalog/products', {
      ...v, name: v.name.trim(), hsnCode: text(v.hsnCode), baseUnit: text(v.baseUnit), packUnit: text(v.packUnit),
      barcode: text(v.barcode), drugSchedule: text(v.drugSchedule), composition: text(v.composition),
    }).subscribe(product => {
      this.saving = false;
      this.saved.emit(product);
    }, e => this.fail(e));
  }

  private fail(e: any) {
    this.saving = false;
    this.failure = e?.error?.message || this.translate.instant('ERP.FAILED');
  }
}
