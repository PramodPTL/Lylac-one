import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { FormBuilder, Validators } from '@angular/forms';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../../services/erp.service';
import { packProblems, UnitSetup } from '../../shared/unit-setup/unit-setup';
import { Medicine, setupOfMedicine, unitsForRequest } from '../../shared/medicine';

/** Adds or changes one medicine of the shared list. The API checks everything again. */
@Component({
  selector: 'ngx-erp-medicine-form',
  templateUrl: './erp-medicine-form.component.html',
  styleUrls: ['../../shared/erp-add-form.scss'],
  standalone: false,
})
export class ErpMedicineFormComponent implements OnInit {
  @Input() medicine: Medicine;
  /** The platform's GST tax classes; while there are none, a medicine has a rate of its own. */
  @Input() classes: any[] = [];
  @Output() saved = new EventEmitter<Medicine>();
  @Output() cancelled = new EventEmitter<void>();

  readonly schedules = ['OTC', 'G', 'H', 'H1', 'X'];
  readonly form = this.fb.group({
    name: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(100)]],
    strength: ['', Validators.maxLength(60)],
    manufacturer: ['', Validators.maxLength(160)],
    genericName: ['', Validators.maxLength(200)],
    brand: ['', Validators.maxLength(120)],
    dosageForm: ['', Validators.maxLength(60)],
    composition: ['', Validators.maxLength(500)],
    hsnCode: ['', Validators.pattern(/^(\d{4}|\d{6}|\d{8})$/)],
    gstRate: [null as number, [Validators.min(0), Validators.max(40)]],
    taxClassId: [null as number],
    drugSchedule: [''],
    prescriptionRequired: [false],
    gtin: ['', Validators.maxLength(20)],
  });
  setup: UnitSetup;
  saving = false;
  failure = '';

  constructor(private fb: FormBuilder, private erp: ErpService, private translate: TranslateService) { }

  get packWrong(): boolean {
    return this.form.touched && packProblems(this.setup).length > 0;
  }

  ngOnInit() {
    this.setup = setupOfMedicine(this.medicine);
    const known = Object.fromEntries(Object.keys(this.form.controls)
      .map(k => [k, (this.medicine as any)?.[k]]).filter(([, v]) => v !== null && v !== undefined));
    this.form.patchValue(known);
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
    this.saving = true;
    this.failure = '';
    const body = { ...this.form.value, ...unitsForRequest(this.setup) };
    const call = this.medicine?.id ? this.erp.putQuietly(`/platform/products/${this.medicine.id}`, body)
      : this.erp.postQuietly('/platform/products', body);
    call.subscribe(m => {
      this.saving = false;
      this.saved.emit(m);
    }, e => {
      this.saving = false;
      this.failure = e?.error?.message || this.translate.instant('ERP.FAILED');
    });
  }
}
