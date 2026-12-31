import { Component, Input, OnDestroy, OnInit } from '@angular/core';
import { AbstractControl, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { forkJoin, Subscription } from 'rxjs';
import { ProductService } from '../services/product.service';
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

  constructor(
    private productService: ProductService,
    private formBuilder: UntypedFormBuilder,
    private toastr: ToastrService,
    private translate: TranslateService,
  ) {
    this.form = this.formBuilder.group({
      prescriptionRequired: [false],
      drugSchedule: [''],
      composition: ['', [Validators.maxLength(COMPOSITION_MAX)]],
      hsnCode: ['', [hsnRule]],
      gstRate: ['', [gstRule]],
    });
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
