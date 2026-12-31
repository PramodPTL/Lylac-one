import { Component, Input, OnDestroy, OnInit } from '@angular/core';
import { AbstractControl, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { forkJoin, Subscription } from 'rxjs';
import { ProductService } from '../services/product.service';
import { ErpService } from '../../../erp/services/erp.service';
import { classRate, gstSplit, TaxClassOption } from '../../../erp/shared/gst-split';
import {
  COMPOSITION_MAX, PharmacyDetails, toPharmacyBody, toPharmacyForm, validGstRate, validHsnCode,
} from './pharmacy-details';

const gstRule = (control: AbstractControl) => (validGstRate(control.value) ? null : { gstRate: true });
const hsnRule = (control: AbstractControl) => (validHsnCode(control.value) ? null : { hsnCode: true });

/**
 * A product's pharmacy details on the product form (ADR 0021): prescription needed, drug
 * schedule, composition, HSN code and GST rate. Saved on their own through
 * /api/v1/private/product/{id}/pharmacy, so they can't fail the product save or the other way round.
 */
@Component({
  selector: 'ngx-product-pharmacy',
  templateUrl: './product-pharmacy.component.html',
  styleUrls: ['./product-pharmacy.component.scss'],
  standalone: false,
})
export class ProductPharmacyComponent implements OnInit, OnDestroy {
  @Input() productId: number;
  /** The product's store, when it may not be the signed-in one. */
  @Input() store: string;

  form: UntypedFormGroup;
  schedules: string[] = [];
  saved = false;
  loading = false;
  loadFailed = false;
  saving = false;
  compositionMax = COMPOSITION_MAX;
  /** Reads only: a save that was sent is left to finish. */
  private reads = new Subscription();
  /** For a pharmacy on the ERP: the platform's tax classes; the product gets one instead of a rate of its own. */
  classes: TaxClassOption[] = [];
  /** A GST-registered pharmacy on the ERP must give the HSN code. */
  registered = false;

  constructor(
    private productService: ProductService,
    private formBuilder: UntypedFormBuilder,
    private toastr: ToastrService,
    private translate: TranslateService,
    private erp: ErpService,
  ) {
    this.form = this.formBuilder.group({
      prescriptionRequired: [false],
      drugSchedule: [''],
      composition: ['', [Validators.maxLength(COMPOSITION_MAX)]],
      hsnCode: ['', [hsnRule]],
      gstRate: ['', [gstRule]],
      taxClassId: [null],
    });
  }

  /** "MRP ₹105 = ₹100 + ₹5 GST" for 105, at the chosen class's rate (GST fix plan phase 2). */
  get example(): { taxable: number; gst: number } {
    const chosen = this.classes.find(c => c.id === this.form.value.taxClassId);
    return chosen ? gstSplit(105, classRate(chosen)) : null;
  }

  ngOnInit() {
    this.load();
  }

  ngOnDestroy() {
    this.reads.unsubscribe();
  }

  load() {
    if (!this.productId) {
      return;
    }
    this.loading = true;
    this.loadFailed = false;
    this.reads.add(forkJoin([
      this.productService.getPharmacyDetails(this.productId, this.store),
      this.productService.getDrugSchedules(this.store),
    ]).subscribe(([details, schedules]) => {
      this.schedules = Array.isArray(schedules) ? schedules : [];
      this.fill(details);
      this.loading = false;
    }, () => {
      this.loadFailed = true;
      this.loading = false;
    }));
    // only a pharmacy on the ERP answers these; any other keeps the rate box and the HSN code optional
    this.erp.getQuietly('/gst/tax-classes').subscribe(list => {
      this.classes = (Array.isArray(list) ? list : []).filter(c => c && c.code);
      if (this.classes.length) {
        this.form.get('taxClassId').setValidators(Validators.required);
        this.form.get('taxClassId').updateValueAndValidity();
      }
    }, () => this.classes = []);
    this.erp.getQuietly('/gst/registration').subscribe(r => {
      this.registered = !!r?.gstScheme && r.gstScheme !== 'UNREGISTERED';
      if (this.registered) {
        this.form.get('hsnCode').setValidators([hsnRule, Validators.required]);
        this.form.get('hsnCode').updateValueAndValidity();
      }
    }, () => this.registered = false);
    forkJoin([this.productService.getPharmacyDetails(this.productId), this.productService.getDrugSchedules()])
      .subscribe(([details, schedules]) => {
        this.schedules = Array.isArray(schedules) ? schedules : [];
        this.fill(details);
        this.loading = false;
      }, () => {
        this.loadFailed = true;
        this.loading = false;
      });
  }

  /** "OTC" reads as over the counter; the others as "Schedule H" and so on. */
  scheduleLabel(code: string): string {
    return code === 'OTC'
      ? this.translate.instant('PRODUCT_PHARMACY.SCHEDULE_OTC')
      : this.translate.instant('PRODUCT_PHARMACY.SCHEDULE_CODE', { code });
  }

  showError(name: string): boolean {
    const control = this.form.get(name);
    return !!control && control.invalid && (control.dirty || control.touched);
  }

  save() {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      this.toastr.error(this.translate.instant('PRODUCT_PHARMACY.FIX_ERRORS'));
      return;
    }
    this.saving = true;
    this.productService.savePharmacyDetails(this.productId, toPharmacyBody(this.form.value), this.store)
    const body = toPharmacyBody(this.form.value);
    if (!this.classes.length) {
      body.taxClassId = null;
    }
    this.productService.savePharmacyDetails(this.productId, body)
      .subscribe(details => {
        this.fill(details);
        this.saving = false;
        this.toastr.success(this.translate.instant('PRODUCT_PHARMACY.SAVED'));
      }, error => {
        this.saving = false;
        this.toastr.error(error?.error?.message || this.translate.instant('PRODUCT_PHARMACY.SAVE_FAILED'));
      });
  }

  private fill(details: PharmacyDetails | null) {
    this.saved = !!details?.saved;
    this.form.reset(toPharmacyForm(details));
  }
}
