import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';

/** Business ERP settings (baseline 5.16). Saving needs the config.manage permission. */
@Component({
  selector: 'ngx-erp-settings',
  templateUrl: './erp-settings.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpSettingsComponent implements OnInit {
  form: FormGroup;
  canEdit = false;
  loading = true;
  readonly schemes = ['REGULAR', 'COMPOSITION', 'UNREGISTERED'];

  constructor(private fb: FormBuilder, private erp: ErpService, private toastr: ToastrService,
    private translate: TranslateService) { }

  ngOnInit() {
    this.canEdit = this.erp.can('config.manage');
    this.form = this.fb.group({
      legalName: ['', Validators.required],
      gstScheme: ['REGULAR'],
      gstin: ['', Validators.pattern(/^$|^\d{2}[A-Z]{5}\d{4}[A-Z][1-9A-Z]Z[0-9A-Z]$/)],
      financialYearStartMonth: [4, [Validators.min(1), Validators.max(12)]],
      prescriptionEnforced: [false],
      creditSalesEnabled: [false],
      maxDiscountPercent: [10, [Validators.min(0), Validators.max(100)]],
      expiryAlertDays: [90, Validators.min(1)],
      countVarianceLimit: [50, Validators.min(1)],
    });
    this.erp.get('/configuration').subscribe(s => {
      this.form.patchValue(s);
      this.loading = false;
      if (!this.canEdit) {
        this.form.disable();
      }
    });
  }

  save() {
    if (this.form.invalid) {
      return;
    }
    this.erp.put('/configuration', this.form.value).subscribe(s => {
      this.form.patchValue(s);
      this.toastr.success(this.translate.instant('ERP.SAVED'));
    });
  }
}
