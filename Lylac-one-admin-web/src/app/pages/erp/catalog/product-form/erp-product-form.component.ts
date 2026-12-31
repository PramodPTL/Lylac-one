import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { FormBuilder, Validators } from '@angular/forms';
import { TranslateService } from '@ngx-translate/core';

import { asList } from '../../../shared/utils/as-list';
import { ErpService } from '../../services/erp.service';
import { productDetails } from '../../shared/erp-product-picker.component';
import { ApiPack } from '../../shared/pack-units';
import {
  emptySetup, factorOf, onlineUnit, packProblems, packsForRequest, UnitSetup,
} from '../../shared/unit-setup/unit-setup';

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
    barcode: ['', Validators.maxLength(40)],
    reorderLevel: [null as number, [Validators.min(0), Validators.pattern(/^\d+$/)]],
    drugSchedule: [''],
    prescriptionRequired: [false],
    composition: ['', Validators.maxLength(500)],
  });
  /** Base unit, packs, content and loose sale, set up in the shared unit form (units plan, phase 2). */
  setup: UnitSetup = emptySetup();

  saving = false;
  failure = '';
  similar: any[] = [];
  /** The name and barcode the shown warning belongs to: adding the same again goes ahead. */
  private warned: string = null;
  private packsKey = '';
  private packsShown: ApiPack[] = [];

  constructor(private fb: FormBuilder, private erp: ErpService, private translate: TranslateService) { }

  /** The packs set up so far, with their size in base units, for the reorder level's pack box. */
  get setupPacks(): ApiPack[] {
    const packs = this.setup.packs.filter(p => p.unitCode)
      .map(p => ({ unitCode: p.unitCode, factor: factorOf(this.setup, p.unitCode) }))
      .filter(p => p.factor > 1 && Number.isFinite(p.factor));
    // the same list keeps the same array, so the field is not set up again on every check
    const key = JSON.stringify(packs);
    if (key !== this.packsKey) {
      this.packsKey = key;
      this.packsShown = packs;
    }
    return this.packsShown;
  }

  /** What is wrong with the unit setup, once the form has been sent. */
  get packWrong(): boolean {
    return this.form.touched && packProblems(this.setup).length > 0;
  }

  /** The shop price is for one online unit: the sold strip, else the smallest sold pack, else the base unit. */
  get priceUnit(): string {
    return onlineUnit(this.setup).code;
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
  /** The reorder level is kept in base units; the field sends them. */
  reorderTyped(level: number) {
    const control = this.form.get('reorderLevel');
    control.setValue(level);
    control.markAsDirty();
  }

  wrong(field: string): boolean {
    const control = this.form.get(field);
    return control.invalid && control.touched;
  }

  submit() {
    this.form.markAllAsTouched();
    if (this.form.invalid || packProblems(this.setup).length || this.saving) {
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
    const u = this.setup;
    const content = u.contentQuantity != null && (u.contentQuantity as any) !== '' && u.contentUnit;
    this.erp.postQuietly('/catalog/products', {
      ...v, name: v.name.trim(), hsnCode: text(v.hsnCode), barcode: text(v.barcode), drugSchedule: text(v.drugSchedule),
      composition: text(v.composition), reorderLevel: v.reorderLevel ?? null,
      baseUnit: u.baseUnit, packs: packsForRequest(u), looseSaleAllowed: u.looseSaleAllowed,
      contentQuantity: content ? +u.contentQuantity : null, contentUnit: content ? u.contentUnit : null,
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
