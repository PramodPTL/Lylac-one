import { Component, OnDestroy, OnInit } from '@angular/core';
import { ActivatedRoute, ParamMap, Router } from '@angular/router';
import { combineLatest, of, Subject, Subscription } from 'rxjs';
import { catchError, startWith, switchMap, tap } from 'rxjs/operators';

import { ChosenStoreService } from '../../shared/services/chosen-store.service';
import { SecurityService } from '../../shared/services/security.service';
import { DataColumn } from '../../shared/ui/data-table/data-table.component';
import { asList } from '../../shared/utils/as-list';
import { CustomersService } from '../services/customer.service';

/** The people who used one store. The API cannot search them (plan B4), so there is no search box. */
@Component({
  selector: 'ngx-customer-list',
  templateUrl: './customer-list.component.html',
  styleUrls: ['./customer-list.component.scss'],
  standalone: false,
})
export class CustomerListComponent implements OnInit, OnDestroy {
  readonly perPage = 20;
  readonly isSuperAdmin = !!this.securityService.isSuperAdmin();
  readonly columns: DataColumn[] = [
    { key: 'name', title: 'COMMON.NAME' },
    { key: 'emailAddress', title: 'COMMON.EMAIL_ADDRESS' },
    { key: 'billing.phone', title: 'ORDERS.PHONE' },
    { key: 'billing.city', title: 'ORDER_EDIT.city' },
  ];

  store: string;
  page = 1;
  customers: any[] = [];
  total = 0;
  loading = true;
  failed = false;

  private again = new Subject<void>();
  private subs = new Subscription();

  constructor(
    private customersService: CustomersService,
    private securityService: SecurityService,
    private route: ActivatedRoute,
    private router: Router,
    private chosenStore: ChosenStoreService,
  ) { }

  /** Only when it may not be the signed-in store (platform admin). */
  get storeParams(): { store: string } | null {
    return this.isSuperAdmin ? { store: this.store } : null;
  }

  ngOnInit() {
    this.subs.add(combineLatest([this.route.queryParamMap, this.again.pipe(startWith(null))]).pipe(
      tap(([params]) => this.read(params)),
      switchMap(() => this.customersService.getCustomers({
        store: this.store, count: this.perPage, page: (this.page - 1) * this.perPage,
      }).pipe(catchError(() => of(null)))),
    ).subscribe(answer => {
      this.loading = false;
      this.failed = !answer;
      this.customers = asList(answer?.customers);
      this.total = answer?.totalPages ?? 0;
    }));
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  rowLink = (customer: any) => ['/pages/customer', customer.id];

  reload() {
    this.again.next();
  }

  show(change: { page?: number; store?: string }) {
    this.router.navigate([], {
      relativeTo: this.route,
      queryParamsHandling: 'merge',
      queryParams: { page: null, ...change },
    });
  }

  private read(params: ParamMap) {
    const store = this.chosenStore.of(params);
    this.page = Math.max(1, Number(params.get('page')) || 1);
    this.loading = true;
    if (store !== this.store) {
      this.store = store;
      this.customers = [];
    }
  }
}
