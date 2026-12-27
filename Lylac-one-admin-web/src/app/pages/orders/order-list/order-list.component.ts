import { Component, OnDestroy, OnInit } from '@angular/core';
import { ActivatedRoute, ParamMap, Router } from '@angular/router';
import { of, Subscription } from 'rxjs';
import { catchError, switchMap, tap } from 'rxjs/operators';

import { ChosenStoreService } from '../../shared/services/chosen-store.service';
import { StorageService } from '../../shared/services/storage.service';
import { DataColumn } from '../../shared/ui/data-table/data-table.component';
import { asList } from '../../shared/utils/as-list';
import {
  listChange, ListQuery, listParams, PAGE_SIZES, readListQuery, SortDirection,
} from '../../shared/utils/list-query';
import { ORDER_STATUSES, orderSearch, orderStatusTone } from '../../shared/utils/order-status';
import { OrdersService } from '../services/orders.service';

/**
 * Orders by status. Tab, search, dates, page, size, sort and (platform admin) store are in the address,
 * so they survive a refresh; the API filters, sorts and pages (ADR 0050).
 */
@Component({
  selector: 'ngx-order-list',
  templateUrl: './order-list.component.html',
  styleUrls: ['./order-list.component.scss'],
  standalone: false,
})
export class OrderListComponent implements OnInit, OnDestroy {
  readonly statuses = ORDER_STATUSES;
  readonly tone = orderStatusTone;
  readonly pageSizes = PAGE_SIZES;
  readonly sorts = ['id', 'date', 'total', 'status', 'customer'];
  readonly isSuperAdmin = !!this.storageService.getUserRoles()?.isSuperadmin;
  readonly columns: DataColumn[] = [
    { key: 'id', title: 'ORDERS.NUMBER', sort: 'id' },
    { key: 'customer', title: 'ORDERS.CUSTOMER', sort: 'customer' },
    { key: 'billing.phone', title: 'ORDERS.PHONE' },
    { key: 'total', title: 'ORDERS.VALUE', type: 'money', sort: 'total' },
    { key: 'datePurchased', title: 'ORDERS.DATE', type: 'date', sort: 'date' },
    { key: 'orderStatus', title: 'ORDERS.STATUS' },
  ];

  store: string;
  status = '';
  search = '';
  /** Days placed, `yyyy-MM-dd`, both included. */
  dates: Record<string, string> = {};
  list: ListQuery = { page: 1, size: 20, sort: null, direction: null };

  orders: any[] = [];
  total = 0;
  loading = true;
  failed = false;
  /** Orders per status; null until known, or when the count could not be read. */
  counts: Record<string, number> | null = null;

  private subs = new Subscription();

  constructor(
    private ordersService: OrdersService,
    private storageService: StorageService,
    private route: ActivatedRoute,
    private router: Router,
    private chosenStore: ChosenStoreService,
  ) { }

  get allCount(): number {
    return Object.values(this.counts).reduce((sum, n) => sum + n, 0);
  }

  ngOnInit() {
    this.subs.add(this.route.queryParamMap.pipe(
      tap(params => this.read(params)),
      // a slow answer for the last tab must not land in this one
      switchMap(() => this.ordersService.getOrders(this.query()).pipe(catchError(() => of(null)))),
    ).subscribe(answer => {
      this.loading = false;
      this.failed = !answer;
      this.orders = asList(answer?.orders);
      this.total = answer?.recordsTotal ?? 0;
    }));
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  rowLink = (order: any) => ['/pages/orders/order-details', order.id];

  name(order: any): string {
    return [order.billing?.firstName, order.billing?.lastName].filter(Boolean).join(' ');
  }

  /** Changes the address; the list follows it. A new filter, sort or size starts at page 1. */
  show(change: Record<string, any>) {
    this.router.navigate([], { relativeTo: this.route, queryParamsHandling: 'merge', queryParams: listChange(change) });
  }

  sortBy(state: { sort: string | null; direction: SortDirection | null }) {
    this.show({ sort: state.sort, dir: state.direction });
  }

  reload() {
    this.loading = true;
    this.counts = null;
    this.countOrders();
    this.subs.add(this.ordersService.getOrders(this.query()).subscribe({
      next: answer => {
        this.loading = this.failed = false;
        this.orders = asList(answer?.orders);
        this.total = answer?.recordsTotal ?? 0;
      },
      error: () => this.loading = false,
    }));
  }

  private read(params: ParamMap) {
    const store = this.chosenStore.of(params);
    this.status = params.get('status') || '';
    this.search = params.get('q') || '';
    this.list = readListQuery(params, { sorts: this.sorts });
    this.dates = Object.fromEntries(['from', 'to'].map(k => [k, params.get(k) || '']).filter(([, v]) => !!v));
    this.loading = true;
    if (store !== this.store) {
      this.store = store;
      this.orders = [];
      this.countOrders();
    }
  }

  private countOrders() {
    this.counts = null;
    this.subs.add(this.ordersService.getStatistics(this.store).subscribe({
      next: answer => this.counts = answer?.orders?.ordersByStatus || null,
      // the list itself says what went wrong; the tabs then have no numbers
      error: () => { },
    }));
  }

  private query() {
    return {
      store: this.store,
      ...listParams(this.list),
      ...(this.status ? { status: this.status } : {}),
      ...this.dates,
      ...orderSearch(this.search),
    };
  }
}
