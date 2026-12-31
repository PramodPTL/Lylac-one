import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { AbstractControl, FormBuilder, ValidationErrors, Validators } from '@angular/forms';
import { TranslateService } from '@ngx-translate/core';

import { asList } from '../../../shared/utils/as-list';
import { ErpService } from '../../services/erp.service';
import { productDetails } from '../../shared/erp-product-picker.component';
import { classRate, gstSplit, TaxClassOption } from '../../shared/gst-split';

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
    price: [null as number, [Validators.required, Validators.min(0.01), Validators.pattern(/^\d+(\.\d{1,2})?$/)]],
    // GST fix plan phase 2: with tax classes loaded the product gets a class, and the rate box is only for when
    // the platform has no class list yet (no GST rate is above 40%)
    gstRate: [null as number, [Validators.required, Validators.min(0), Validators.max(40)]],
    taxClassId: [null as number],
    hsnCode: ['', Validators.pattern(/^(\d{4}|\d{6}|\d{8})$/)],
    baseUnit: ['TABLET', [Validators.required, Validators.pattern(/^\s*[A-Za-z0-9_]{1,20}\s*$/)]],
    packUnit: ['', Validators.pattern(/^\s*[A-Za-z0-9_]{1,20}\s*$/)],
    packSize: [null as number, [Validators.min(2), Validators.pattern(/^\d+$/)]],
    barcode: ['', Validators.maxLength(64)],
    drugSchedule: [''],
    prescriptionRequired: [false],
    composition: ['', Validators.maxLength(500)],
  }, { validators: wholePack });

  saving = false;
  failure = '';
  similar: any[] = [];
  /** The platform's tax classes; while there are none, the product keeps a rate of its own. */
  classes: TaxClassOption[] = [];
  /** A GST-registered business must give the HSN code. */
  registered = false;
  /** The class the HSN code is suggested for; shown, never applied by itself. */
  suggested: { taxClassId: number; name: string } = null;
  /** The name and barcode the shown warning belongs to: adding the same again goes ahead. */
  private warned: string = null;

  constructor(private fb: FormBuilder, private erp: ErpService, private translate: TranslateService) { }

  get packWrong(): boolean {
    return this.form.hasError('pack') && (this.form.controls.packUnit.touched || this.form.controls.packSize.touched);
  }

  get warning(): boolean {
    return !!this.similar.length && this.warned === this.identity;
  }

  /** The chosen class, if any. */
  get chosenClass(): TaxClassOption {
    return this.classes.find(c => c.id === this.form.value.taxClassId) ?? null;
  }

  /** "MRP ₹105 = ₹100 + ₹5 GST" for the price typed, at the chosen class's rate (or the rate typed). */
  get split(): { taxable: number; gst: number } {
    const rate = this.classes.length ? classRate(this.chosenClass) : this.form.value.gstRate;
    return gstSplit(this.form.value.price, rate);
  }

  private get identity(): string {
    return JSON.stringify([this.form.value.name, this.form.value.barcode]);
  }

  useSuggested() {
    if (this.suggested) {
      this.form.controls.taxClassId.setValue(this.suggested.taxClassId);
      this.form.controls.taxClassId.markAsDirty();
    }
  }

  ngOnInit() {
    this.erp.getQuietly('/gst/tax-classes').subscribe(list => {
      this.classes = asList<TaxClassOption>(list).filter(c => c && c.code);
      if (this.classes.length) {
        this.form.controls.taxClassId.setValidators(Validators.required);
        this.form.controls.gstRate.setValidators([Validators.min(0), Validators.max(40)]);
        this.form.controls.taxClassId.updateValueAndValidity();
        this.form.controls.gstRate.updateValueAndValidity();
      }
    }, () => { /* no classes: the rate box stays */ });
    this.erp.getQuietly('/gst/registration').subscribe(r => {
      this.registered = !!r && !!r.gstScheme && r.gstScheme !== 'UNREGISTERED';
      if (this.registered) {
        this.form.controls.hsnCode.setValidators([Validators.required, Validators.pattern(/^(\d{4}|\d{6}|\d{8})$/)]);
        this.form.controls.hsnCode.updateValueAndValidity();
      }
    }, () => { /* unknown: the backend still checks */ });
    this.form.controls.hsnCode.valueChanges.subscribe(code => this.suggest(code));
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

  private suggest(code: string) {
    const hsn = (code ?? '').trim();
    this.suggested = null;
    if (!this.classes.length || !/^(\d{4}|\d{6}|\d{8})$/.test(hsn)) {
      return;
    }
    this.erp.getQuietly('/gst/tax-classes/suggest', { hsn }).subscribe(found => {
      const current = (this.form.controls.hsnCode.value ?? '').trim();
      this.suggested = found && found.taxClassId && current === hsn ? found : null;
    }, () => this.suggested = null);
  }

  private save() {
    this.saving = true;
    const v = this.form.value;
    const text = (s: string) => (s ?? '').trim() || null;
    this.erp.postQuietly('/catalog/products', {
      ...v, name: v.name.trim(), hsnCode: text(v.hsnCode), baseUnit: text(v.baseUnit), packUnit: text(v.packUnit),
      taxClassId: this.classes.length ? v.taxClassId : null,
      gstRate: this.classes.length ? classRate(this.chosenClass) : v.gstRate,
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
