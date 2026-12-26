import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';

import { asList } from '../../shared/utils/as-list';
import { OrdersService } from '../services/orders.service';

type Part = 'billing' | 'delivery';

/** The contact and address details of one order. They belong to the order, not to the customer's account. */
@Component({
  selector: 'ngx-order-edit',
  templateUrl: './order-edit.component.html',
  styleUrls: ['./order-edit.component.scss'],
  standalone: false,
})
export class OrderEditComponent implements OnInit {
  @Input() order: any;
  /** Only when it is not the signed-in store (platform admin). */
  @Input() store: string;
  @Output() saved = new EventEmitter<void>();
  @Output() cancelled = new EventEmitter<void>();

  form: FormGroup;
  parts: Part[];
  countries: any[] = [];
  zones: Record<Part, any[]> = { billing: [], delivery: [] };
  saving = false;

  constructor(
    private orders: OrdersService,
    private fb: FormBuilder,
    private translate: TranslateService,
    private toastr: ToastrService,
  ) { }

  ngOnInit() {
    // an order for pickup has no delivery address
    this.parts = this.order.delivery ? ['billing', 'delivery'] : ['billing'];
    this.form = this.fb.group({
      emailAddress: [this.order.customer?.emailAddress || this.order.billing?.email || '',
        [Validators.required, Validators.email]],
      ...Object.fromEntries(this.parts.map(part => [part, this.address(this.order[part] || {}, part)])),
    });
    this.orders.getCountry().subscribe({ next: list => this.countries = asList(list), error: () => { } });
    this.parts.forEach(part => this.loadZones(part));
  }

  chooseCountry(part: Part) {
    this.form.get(part).patchValue({ zone: '', state: '' });
    this.loadZones(part);
  }

  missing(part: Part, field: string): boolean {
    const control = this.form.get([part, field]);
    return control.touched && control.invalid;
  }

  save() {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving = true;
    const value = this.form.value;
    const body = {
      emailAddress: value.emailAddress,
      billing: this.toAddress(value.billing),
      // the API reads both addresses
      delivery: value.delivery ? this.toAddress(value.delivery) : {},
    };
    this.orders.updateOrder(this.order.id, body, this.store).subscribe({
      next: () => {
        this.saving = false;
        this.toastr.success(this.translate.instant('ORDER_EDIT.SAVED'));
        this.saved.emit();
      },
      // the interceptor says why; the form stays open with what was typed
      error: () => this.saving = false,
    });
  }

  private address(from: any, part: Part): FormGroup {
    const need = part === 'billing' ? [Validators.required] : [];
    return this.fb.group({
      firstName: [from.firstName || '', need],
      lastName: [from.lastName || '', need],
      phone: [from.phone || '', [...need, Validators.minLength(10)]],
      address: [from.address || '', need],
      city: [from.city || '', need],
      postalCode: [from.postalCode || '', need],
      country: [from.country || 'IN', need],
      zone: [from.zone || ''],
      state: [from.stateProvince || ''],
      company: [from.company || ''],
    });
  }

  private loadZones(part: Part) {
    const country = this.form.get([part, 'country']).value;
    if (!country) {
      this.zones[part] = [];
      return;
    }
    this.orders.getZones(country).subscribe({
      next: list => this.zones[part] = asList(list),
      error: () => this.zones[part] = [],
    });
  }

  /** `zone` is a state of the country's list, `bilstateOther` a typed one; the API keeps them apart. */
  private toAddress(value: any) {
    const { state, zone, ...rest } = value;
    return { ...rest, zone: zone || null, bilstateOther: zone ? null : state || null, billingAddress: false };
  }
}
