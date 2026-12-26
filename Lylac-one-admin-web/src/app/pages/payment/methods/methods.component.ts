import { Component, OnInit } from '@angular/core';

import { SecurityService } from '../../shared/services/security.service';
import { asList } from '../../shared/utils/as-list';
import { PAYMENT_FIELDS } from '../payment-fields';
import { PaymentService } from '../services/payment.service';

/** The payment methods the country of the store allows, and which of them customers can use. */
@Component({
  selector: 'ngx-payment-methods',
  templateUrl: './methods.component.html',
  styleUrls: ['./methods.component.scss'],
  standalone: false,
})
export class PaymentMethodsComponent implements OnInit {
  readonly fields = PAYMENT_FIELDS;
  readonly store = localStorage.getItem('merchant');
  /** The platform admin has no settings page; the way back is the menu. */
  readonly back = this.security.isSuperAdmin() ? null : '/pages/store-management/settings';

  methods: any[] = [];
  loading = true;
  failed = false;

  constructor(private paymentService: PaymentService, private security: SecurityService) { }

  ngOnInit() {
    this.load();
  }

  load() {
    this.loading = true;
    this.failed = false;
    this.paymentService.getPaymentModules().subscribe({
      next: list => {
        this.methods = asList(list);
        this.loading = false;
      },
      error: () => {
        this.failed = true;
        this.loading = false;
      },
    });
  }
}
