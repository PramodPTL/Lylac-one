import { Component, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { Observable, of } from 'rxjs';

import { buildQuillModules, quillHtmlValueGetter } from '../../shared/editor/quill-config';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { PAYMENT_FIELDS, PaymentField } from '../payment-fields';
import { PaymentService } from '../services/payment.service';

/** One payment method of the store: on or off, chosen first or not, and the keys it needs. */
@Component({
  selector: 'ngx-payment-configure',
  templateUrl: './configure.component.html',
  styleUrls: ['./configure.component.scss'],
  standalone: false,
})
export class ConfigureComponent implements OnInit {
  readonly editorConfig = buildQuillModules();
  readonly htmlValueGetter = quillHtmlValueGetter;

  code: string;
  fields: PaymentField[] = [];
  form: FormGroup;
  loading = true;
  failed = false;
  notFound = false;
  saving = false;

  /** Keys as saved: one without a field here must survive a save. */
  private savedKeys: Record<string, any> = {};

  constructor(
    private paymentService: PaymentService,
    private fb: FormBuilder,
    private route: ActivatedRoute,
    private router: Router,
    private confirm: ConfirmService,
    private toastr: ToastrService,
    private translate: TranslateService,
  ) { }

  ngOnInit() {
    this.code = this.route.snapshot.paramMap.get('id');
    this.load();
  }

  load() {
    this.fields = PAYMENT_FIELDS[this.code];
    this.loading = true;
    this.failed = this.notFound = false;
    this.paymentService.getPaymentModulesDetails(this.code).subscribe({
      next: saved => {
        this.loading = false;
        // a method without a form would be saved without its keys
        this.notFound = !this.fields;
        if (this.fields) {
          this.fill(saved || {});
        }
      },
      error: error => {
        this.loading = false;
        this.notFound = error?.status === 404;
        this.failed = !this.notFound;
      },
    });
  }

  missing(field: PaymentField): boolean {
    const control = this.form.get(['keys', field.name]);
    return control.touched && control.invalid;
  }

  save() {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      this.toastr.error(this.translate.instant('STORE_FORM.FIX_ERRORS'));
      return;
    }
    this.saving = true;
    const { active, defaultSelected, keys } = this.form.value;
    this.paymentService.savePayment({
      code: this.code, active, defaultSelected, integrationKeys: { ...this.savedKeys, ...keys }, integrationOptions: null,
    }).subscribe({
      next: () => {
        this.saving = false;
        this.form.markAsPristine();
        this.toastr.success(this.translate.instant('PAYMENT.SAVED'));
        this.router.navigate(['/pages/payment/methods']);
      },
      // the global error interceptor says why; the form keeps what was typed
      error: () => this.saving = false,
    });
  }

  /** Asked by the router before it leaves this page. */
  canDeactivate(): Observable<boolean> {
    return !this.form?.dirty ? of(true) : this.confirm.ask({
      heading: 'UI.DISCARD', text: 'UI.DISCARD_TEXT', danger: true,
      confirm: 'UI.DISCARD_CONFIRM', cancel: 'UI.KEEP_EDITING',
    });
  }

  private fill(saved: any) {
    this.savedKeys = saved.integrationKeys || {};
    this.form = this.fb.group({
      active: [!!saved.active],
      defaultSelected: [!!saved.defaultSelected],
      keys: this.fb.group(Object.fromEntries(this.fields.map(({ name, required }) => {
        const value = this.savedKeys[name];
        return [name, [(Array.isArray(value) ? value[0] : value) ?? '', required ? Validators.required : []]];
      }))),
    });
  }
}
