import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { FormBuilder, Validators } from '@angular/forms';
import { TranslateService } from '@ngx-translate/core';

import { asList } from '../../../shared/utils/as-list';
import { ErpService } from '../../services/erp.service';

const plain = (name: string) => (name ?? '').toLowerCase().replace(/[\s.,()/&+-]+/g, '');

/**
 * Suppliers a new one may repeat: the same GSTIN, the same name but for case, spaces and punctuation, or
 * one name that begins the other ("Mahaveer" and "Mahaveer Distributors").
 */
export const similarSuppliers = (suppliers: any[], name: string, gstin: string): any[] => {
  const wanted = plain(name);
  const tax = (gstin ?? '').trim().toUpperCase();
  return asList<any>(suppliers).filter(s => {
    const other = plain(s.name);
    return (!!tax && s.gstin === tax) || (!!wanted && other === wanted)
      || (Math.min(wanted.length, other.length) >= 4 && (other.startsWith(wanted) || wanted.startsWith(other)));
  }).slice(0, 5);
};

/** Adds a supplier, from the Suppliers tab and from a purchase bill, after a warning about likely duplicates. */
@Component({
  selector: 'ngx-erp-supplier-form',
  templateUrl: './erp-supplier-form.component.html',
  styleUrls: ['../../shared/erp-add-form.scss'],
  standalone: false,
})
export class ErpSupplierFormComponent implements OnInit {
  @Input() name = '';
  @Input() canUse = false;
  @Input() canCancel = true;
  @Output() saved = new EventEmitter<any>();
  @Output() used = new EventEmitter<any>();
  @Output() cancelled = new EventEmitter<void>();

  readonly form = this.fb.group({
    name: ['', [Validators.required, Validators.pattern(/\S/)]],
    gstin: ['', Validators.pattern(/^\s*[0-9A-Za-z]{15}\s*$/)],
    // a supplier with a GSTIN is regular or composition (a composition bill gives no input tax credit)
    gstType: ['REGULAR'],
    stateCode: ['', Validators.pattern(/^\d{2}$/)],
    phone: [''],
    drugLicence: [''],
    paymentTermsDays: [30, [Validators.required, Validators.min(0), Validators.max(365)]],
    openingBalance: [0, [Validators.required, Validators.min(0)]],
  });
  saving = false;
  failure = '';
  similar: any[] = [];
  private warned: string = null;

  constructor(private fb: FormBuilder, private erp: ErpService, private translate: TranslateService) { }

  get warning(): boolean {
    return !!this.similar.length && this.warned === this.identity;
  }

  private get identity(): string {
    return JSON.stringify([this.form.value.name, this.form.value.gstin]);
  }

  ngOnInit() {
    this.form.patchValue({ name: (this.name ?? '').trim() });
  }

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
    // the whole list, read now: another counter may have added the supplier since the page opened
    this.erp.getQuietly('/purchasing/suppliers').subscribe(all => {
      this.saving = false;
      this.similar = similarSuppliers(all, this.form.value.name, this.form.value.gstin);
      this.warned = identity;
      if (!this.similar.length) {
        this.save();
      }
    }, e => this.fail(e));
  }

  private save() {
    this.saving = true;
    const v = this.form.value;
    const gstin = (v.gstin ?? '').trim();
    this.erp.postQuietly('/purchasing/suppliers',
      { ...v, name: v.name.trim(), gstin, gstType: gstin ? v.gstType : 'UNREGISTERED' })
      .subscribe(supplier => {
        this.saving = false;
        this.similar = [];
        this.warned = null;
        this.form.reset({
          name: '', gstin: '', gstType: 'REGULAR', stateCode: '', phone: '', drugLicence: '', paymentTermsDays: 30,
          openingBalance: 0,
        });
        this.saved.emit(supplier);
      }, e => this.fail(e));
  }

  private fail(e: any) {
    this.saving = false;
    this.failure = e?.error?.message || this.translate.instant('ERP.FAILED');
  }
}
