import { Component, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { Subscription } from 'rxjs';

import { OrdersService } from '../../orders/services/orders.service';
import { SecurityService } from '../../shared/services/security.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { DataColumn } from '../../shared/ui/data-table/data-table.component';
import { asList } from '../../shared/utils/as-list';
import { orderStatusTone } from '../../shared/utils/order-status';
import { CustomerFormComponent } from '../customer-form/customer-form.component';
import { CustomersService } from '../services/customer.service';

/** One customer: who they are, where they live, and what they ordered at this store. */
@Component({
  selector: 'ngx-customer-details',
  templateUrl: './customer-details.component.html',
  styleUrls: ['./customer-details.component.scss'],
  standalone: false,
})
export class CustomerDetailsComponent implements OnInit, OnDestroy {
  @ViewChild(CustomerFormComponent) editForm: CustomerFormComponent;

  /** Only platform admins may change or delete an account; the API refuses the others (ADR 0017). */
  readonly isSuperAdmin = !!this.security.isSuperAdmin();
  readonly perPage = 10;
  readonly tone = orderStatusTone;
  readonly columns: DataColumn[] = [
    { key: 'id', title: 'ORDERS.NUMBER' },
    { key: 'datePurchased', title: 'ORDERS.DATE', type: 'date' },
    { key: 'total', title: 'ORDERS.VALUE', type: 'money' },
    { key: 'orderStatus', title: 'ORDERS.STATUS' },
  ];

  id: string;
  /** Only when it is not the signed-in store (platform admin). */
  store: string;
  customer: any;
  loading = true;
  failed = false;
  notFound = false;
  editing = false;
  /** Names of the states in the customer's addresses, by code. */
  states: Record<string, string> = {};

  orders: any[] = [];
  page = 1;
  total = 0;
  ordersLoading = true;
  ordersFailed = false;

  private subs = new Subscription();

  constructor(
    private customers: CustomersService,
    private ordersService: OrdersService,
    private security: SecurityService,
    private route: ActivatedRoute,
    private router: Router,
    private confirm: ConfirmService,
    private toastr: ToastrService,
    private translate: TranslateService,
  ) { }

  get storeParams(): { store: string } | null {
    return this.store ? { store: this.store } : null;
  }

  get name(): string {
    return [this.customer?.firstName, this.customer?.lastName].filter(Boolean).join(' ');
  }

  ngOnInit() {
    this.id = this.route.snapshot.paramMap.get('id');
    this.store = (this.isSuperAdmin && this.route.snapshot.queryParamMap.get('store')) || undefined;
    this.load();
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  orderLink = (order: any) => ['/pages/orders/order-details', order.id];

  load() {
    this.loading = true;
    this.failed = this.notFound = false;
    this.subs.add(this.customers.getCustomerDetails(this.id, this.store).subscribe({
      next: customer => {
        this.customer = customer;
        this.loading = false;
        this.loadStates();
        this.loadOrders(1);
      },
      error: error => {
        this.loading = false;
        this.notFound = error?.status === 404;
        this.failed = !this.notFound;
      },
    }));
  }

  /**
   * Asks the order list by email. `GET /private/orders/customers/{id}` answers an error for a customer
   * without orders, and for one who ordered a product that was deleted since (plan B13, B14).
   */
  loadOrders(page = this.page) {
    const email = this.customer.emailAddress;
    this.page = page;
    this.ordersLoading = true;
    this.ordersFailed = false;
    this.subs.add(this.ordersService.getOrders({
      ...this.storeParams, email, count: this.perPage, page: page - 1,
    }).subscribe({
      next: answer => {
        // the API looks for a part of the email: "asha@…" also finds "natasha@…"
        this.orders = asList<any>(answer?.orders)
          .filter(order => !order.billing?.email || order.billing.email.toLowerCase() === email.toLowerCase());
        this.total = answer?.recordsTotal ?? 0;
        this.ordersLoading = false;
      },
      error: () => {
        this.ordersFailed = true;
        this.ordersLoading = false;
      },
    }));
  }

  place(address: any): string {
    return [address.city, address.stateProvince || this.states[address.zone], address.postalCode]
      .filter(Boolean).join(', ');
  }

  onEdited() {
    this.editing = false;
    this.load();
  }

  remove() {
    this.confirm.ask({
      heading: 'CUSTOMERS.DELETE', text: 'CUSTOMERS.DELETE_TEXT', confirm: 'CUSTOMERS.DELETE_CONFIRM', danger: true,
      params: { name: this.name },
    }).subscribe(sure => {
      if (sure) {
        this.customers.deleteCustomer(this.id, this.store).subscribe({
          next: () => {
            this.toastr.success(this.translate.instant('CUSTOMERS.DELETED'));
            this.router.navigate(['/pages/customer/list'], { queryParams: this.storeParams });
          },
          // the global error interceptor says why
          error: () => { },
        });
      }
    });
  }

  private loadStates() {
    const coded = [this.customer.billing, this.customer.delivery].filter(a => a?.zone && a.country);
    new Set(coded.map(a => a.country)).forEach(country =>
      this.subs.add(this.customers.getZones(country).subscribe({
        next: list => asList<any>(list).forEach(zone => this.states[zone.code] = zone.name),
        // the address then shows without the state
        error: () => { },
      })));
  }
}
