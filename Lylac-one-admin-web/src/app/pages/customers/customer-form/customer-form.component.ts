import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { Observable, of } from 'rxjs';

import { ConfigService } from '../../shared/services/config.service';
import { StorageService } from '../../shared/services/storage.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { asList } from '../../shared/utils/as-list';
import { CustomersService } from '../services/customer.service';

type Part = 'billing' | 'delivery';

/** Adds a customer, or changes an account. The API lets only platform admins change one (ADR 0017). */
@Component({
  selector: 'ngx-customer-form',
  templateUrl: './customer-form.component.html',
  styleUrls: ['./customer-form.component.scss'],
  standalone: false,
})
export class CustomerFormComponent implements OnInit {
  /** The account to change; none adds a new one. */
  @Input() customer: any;
  /** Only when it is not the signed-in store (platform admin). */
  @Input() store: string;
  @Output() saved = new EventEmitter<any>();
  @Output() cancelled = new EventEmitter<void>();

  form: FormGroup;
  countries: any[] = [];
  languages: any[] = [];
  zones: Record<Part, any[]> = { billing: [], delivery: [] };
  saving = false;

  constructor(
    private customers: CustomersService,
    private config: ConfigService,
    private storage: StorageService,
    private fb: FormBuilder,
    private confirm: ConfirmService,
    private translate: TranslateService,
    private toastr: ToastrService,
  ) { }

  /** The delivery address shows once there is one; the API cannot take it away again. */
  get parts(): Part[] {
    return this.form.get('delivery').enabled ? ['billing', 'delivery'] : ['billing'];
  }

  ngOnInit() {
    const from = this.customer || {};
    this.form = this.fb.group({
      emailAddress: [from.emailAddress || '', [Validators.required, Validators.email]],
      language: [from.language || this.storage.getLanguage() || 'en'],
      billing: this.address(from.billing || {}, true),
      delivery: this.address(from.delivery || {}, false),
    });
    this.customers.getCountry().subscribe({ next: list => this.countries = asList(list), error: () => { } });
    this.loadZones('billing');
    if (from.delivery) {
      this.loadZones('delivery');
    } else {
      this.form.get('delivery').disable();
    }
    if (!this.customer) {
      this.loadLanguages();
    }
  }

  addDelivery(wanted: boolean) {
    const delivery = this.form.get('delivery');
    if (wanted) {
      delivery.enable();
      this.loadZones('delivery');
    } else {
      delivery.disable();
    }
  }

  chooseCountry(part: Part) {
    this.form.get(part).patchValue({ zone: '', state: '' });
    this.loadZones(part);
  }

  missing(part: Part, field: string): boolean {
    const control = this.form.get([part, field]);
    return control.touched && control.invalid;
  }

  canLeave(): Observable<boolean> {
    return !this.form?.dirty ? of(true) : this.confirm.ask({
      heading: 'UI.DISCARD', text: 'UI.DISCARD_TEXT', danger: true,
      confirm: 'UI.DISCARD_CONFIRM', cancel: 'UI.KEEP_EDITING',
    });
  }

  save() {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.toastr.error(this.translate.instant('STORE_FORM.FIX_ERRORS'));
      return;
    }
    this.saving = true;
    const { emailAddress, language, billing, delivery } = this.form.value;
    const body = {
      emailAddress,
      billing: this.toAddress(billing),
      ...(delivery ? { delivery: this.toAddress(delivery) } : {}),
      ...(this.customer ? {} : { language }),
    };
    const call = this.customer
      ? this.customers.updateCustomers(body, this.customer.id, this.store)
      : this.customers.addCustomers(body, this.store);
    call.subscribe({
      next: answer => {
        this.saving = false;
        this.form.markAsPristine();
        this.toastr.success(this.translate.instant(this.customer ? 'CUSTOMERS.SAVED' : 'CUSTOMERS.ADDED'));
        this.saved.emit(answer);
      },
      // the interceptor says why (the email may be taken); the form keeps what was typed
      error: () => this.saving = false,
    });
  }

  private address(from: any, needed: boolean): FormGroup {
    const need = needed ? [Validators.required] : [];
    return this.fb.group({
      firstName: [from.firstName || '', need],
      lastName: [from.lastName || '', need],
      phone: [from.phone || '', [...need, Validators.minLength(10), Validators.maxLength(13)]],
      address: [from.address || '', need],
      city: [from.city || '', need],
      postalCode: [from.postalCode || '', need],
      company: [from.company || ''],
      country: [from.country || 'IN', need],
      zone: [from.zone || ''],
      state: [from.stateProvince || ''],
    });
  }

  private loadLanguages() {
    this.config.getListOfSupportedLanguages(this.store || this.storage.getMerchant()).subscribe({
      next: list => {
        this.languages = asList(list);
        const codes = this.languages.map(l => l.code);
        if (codes.length && !codes.includes(this.form.get('language').value)) {
          this.form.patchValue({ language: codes[0] });
        }
      },
      error: () => { },
    });
  }

  private loadZones(part: Part) {
    const country = this.form.get([part, 'country']).value;
    this.zones[part] = [];
    if (country) {
      this.customers.getZones(country).subscribe({
        next: list => this.zones[part] = asList(list),
        error: () => { },
      });
    }
  }

  /** `zone` is a state of the country's list, `stateProvince` a typed one. */
  private toAddress(value: any) {
    const { state, zone, ...rest } = value;
    return { ...rest, zone: zone || null, stateProvince: zone ? null : state || null };
  }
}
