import { Component, ViewChild } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { Observable, of } from 'rxjs';

import { SecurityService } from '../../shared/services/security.service';
import { CustomerFormComponent } from '../customer-form/customer-form.component';

@Component({
  selector: 'ngx-customer-create',
  template: `
    <ngx-page-header [heading]="'CUSTOMERS.ADD' | translate" backLink="/pages/customer/list" [backParams]="params"
      [backLabel]="'NAV.CUSTOMERS' | translate"></ngx-page-header>
    <section class="ly-card">
      <ngx-customer-form [store]="store" (saved)="open($event)" (cancelled)="back()"></ngx-customer-form>
    </section>
  `,
  styles: ['.ly-card { max-width: 48rem; background: var(--ly-color-surface); ' +
    'border: 1px solid var(--ly-color-border); border-radius: var(--ly-radius-card); }'],
  standalone: false,
})
export class CustomerCreateComponent {
  @ViewChild(CustomerFormComponent) form: CustomerFormComponent;

  /** The store the list was showing (platform admin). */
  readonly store = (this.security.isSuperAdmin() && this.route.snapshot.queryParamMap.get('store')) || undefined;
  readonly params = this.store ? { store: this.store } : null;

  constructor(private route: ActivatedRoute, private router: Router, private security: SecurityService) { }

  open(customer: any) {
    this.router.navigate(['/pages/customer', customer.id], { queryParams: this.params, replaceUrl: true });
  }

  back() {
    this.router.navigate(['/pages/customer/list'], { queryParams: this.params });
  }

  /** Asked by the router before it leaves this page. */
  canDeactivate(): Observable<boolean> {
    return this.form ? this.form.canLeave() : of(true);
  }
}
