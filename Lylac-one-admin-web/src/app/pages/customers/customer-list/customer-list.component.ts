import { Component, OnDestroy, OnInit } from '@angular/core';
import { ActivatedRoute, ParamMap, Router } from '@angular/router';
import { combineLatest, of, Subject, Subscription } from 'rxjs';
import { catchError, startWith, switchMap, tap } from 'rxjs/operators';

import { ChosenStoreService } from '../../shared/services/chosen-store.service';
import { SecurityService } from '../../shared/services/security.service';
import { DataColumn } from '../../shared/ui/data-table/data-table.component';
import { asList } from '../../shared/utils/as-list';
import {
  listChange, ListQuery, listParams, PAGE_SIZES, readListQuery, SortDirection,
} from '../../shared/utils/list-query';
import { CustomersService } from '../services/customer.service';

/**
 * The people who used one store: searched by name, e-mail or phone, sorted and paged by the API,
 * with the search, page, size and sort in the address (ADR 0050).
 */
@Component({
  selector: 'ngx-customer-list',
  templateUrl: './customer-list.component.html',
  styleUrls: ['./customer-list.component.scss'],
  standalone: false,
})
export class CustomerListComponent implements OnInit, OnDestroy {
  readonly pageSizes = PAGE_SIZES;
  readonly sorts = ['name', 'email', 'created'];
  readonly isSuperAdmin = !!this.securityService.isSuperAdmin();
  readonly columns: DataColumn[] = [
    { key: 'name', title: 'COMMON.NAME', sort: 'name' },
    { key: 'emailAddress', title: 'COMMON.EMAIL_ADDRESS', sort: 'email' },
    { key: 'billing.phone', title: 'ORDERS.PHONE' },
    { key: 'billing.city', title: 'ORDER_EDIT.city' },
  ];

  store: string;
  query: ListQuery = { page: 1, size: 20, sort: null, direction: null };
  search = '';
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
        store: this.store, ...listParams(this.query), ...(this.search ? { q: this.search } : {}),
      }).pipe(catchError(() => of(null)))),
    ).subscribe(answer => {
      this.loading = false;
      this.failed = !answer;
      this.customers = asList(answer?.customers);
      this.total = answer?.recordsTotal ?? 0;
      // a search left fewer pages than the page in the address
      const last = Math.max(1, Math.ceil(this.total / this.query.size));
      if (answer && !this.customers.length && this.total && this.query.page > last) {
        this.show({ page: last });
      }
    }));
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  rowLink = (customer: any) => ['/pages/customer', customer.id];

  reload() {
    this.again.next();
  }

  /** Changes the address; the list follows it. A new search, sort or size starts at page 1. */
  show(change: Record<string, any>) {
    this.router.navigate([], { relativeTo: this.route, queryParamsHandling: 'merge', queryParams: listChange(change) });
  }

  sortBy(state: { sort: string | null; direction: SortDirection | null }) {
    this.show({ sort: state.sort, dir: state.direction });
  }

  private read(params: ParamMap) {
    const store = this.chosenStore.of(params);
    this.query = readListQuery(params, { sorts: this.sorts });
    this.search = (params.get('q') || '').trim();
    this.loading = true;
    if (store !== this.store) {
      this.store = store;
      this.customers = [];
    }
  }
}
