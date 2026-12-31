import { Component, OnDestroy, OnInit } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { forkJoin, Observable, Subscription } from 'rxjs';
import { map } from 'rxjs/operators';

import { OrdersService } from '../orders/services/orders.service';
import { CurrentStoreService } from '../shared/services/current-store.service';
import { StorageService } from '../shared/services/storage.service';
import { UserService } from '../shared/services/user.service';
import { DataColumn, RowAction } from '../shared/ui/data-table/data-table.component';
import { asList } from '../shared/utils/as-list';
import { orderStatusTone } from '../shared/utils/order-status';

const NEW = 'ORDERED';
const PREPARING = 'PROCESSED';
const QUEUE_SIZE = 5;

/** One list of the page; it loads and fails on its own. */
interface Part {
  rows: any[];
  loading: boolean;
  failed: boolean;
}

/** What the store has to do now. Staff who may not read orders see their store only. */
@Component({
  selector: 'ngx-home',
  templateUrl: './home.component.html',
  styleUrls: ['./home.component.scss'],
  standalone: false,
})
export class HomeComponent implements OnInit, OnDestroy {
  readonly tone = orderStatusTone;
  readonly store$ = this.currentStore.store$;
  readonly columns: DataColumn[] = [
    { key: 'id', title: 'ORDERS.NUMBER' },
    { key: 'customer', title: 'ORDERS.CUSTOMER' },
    { key: 'total', title: 'ORDERS.VALUE', type: 'money' },
    { key: 'orderStatus', title: 'ORDERS.STATUS' },
  ];
  readonly recentColumns: DataColumn[] = [
    ...this.columns.slice(0, 3),
    { key: 'datePurchased', title: 'ORDERS.DATE', type: 'date' },
    this.columns[3],
  ];
  readonly queueActions: RowAction[] = [
    { id: 'accept', label: 'HOME.ACCEPT', when: order => order.orderStatus === NEW && !this.accepting.has(order.id) },
  ];

  readonly seesOrders = this.is('isSuperadmin', 'isAdmin', 'isAdminRetail', 'isAdminOrder');
  readonly seesProducts = this.is('isSuperadmin', 'isAdmin', 'isAdminRetail', 'isAdminCatalogue');

  /** The platform admin sees all pharmacies instead: their own store is not one. */
  readonly platform = this.is('isSuperadmin');
  readonly setsUp = this.is('isAdmin', 'isAdminRetail') && !this.platform;

  numbers: any = null;
  counting = true;
  queue: Part = { rows: [], loading: true, failed: false };
  recent: Part = { rows: [], loading: true, failed: false };

  private accepting = new Set<number>();
  private subs = new Subscription();

  constructor(
    private orders: OrdersService,
    private users: UserService,
    private currentStore: CurrentStoreService,
    private storage: StorageService,
    private translate: TranslateService,
    private toastr: ToastrService,
  ) { }

  ngOnInit() {
    if (!this.platform) {
      this.rememberStore();
    }
    if (this.seesOrders && !this.platform) {
      this.reload();
    }
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  reload() {
    this.count();
    this.loadQueue();
    this.loadRecent();
  }

  /** The number, or nothing (a dash) when it could not be read. */
  orderCount(status: string): number | null {
    const counts = this.numbers?.orders?.ordersByStatus;
    return counts ? counts[status] || 0 : null;
  }

  rowLink = (order: any) => ['/pages/orders/order-details', order.id];

  name(order: any): string {
    return [order.billing?.firstName, order.billing?.lastName].filter(Boolean).join(' ');
  }

  liveUrl(store: any): string {
    return this.currentStore.liveUrl(store);
  }

  place(store: any): string {
    const at = store.address;
    return [at?.address, at?.city, at?.stateProvince, at?.postalCode].filter(Boolean).join(', ');
  }

  accept(order: any) {
    this.accepting.add(order.id);
    const date = new Date().toISOString().slice(0, 10);
    this.subs.add(this.orders.addHistory(order.id, { status: PREPARING, comments: '', date }).subscribe({
      next: () => {
        this.accepting.delete(order.id);
        this.toastr.success(this.translate.instant('ORDER_STEP.DONE',
          { id: order.id, status: this.translate.instant(`ORDER_STATUS.${PREPARING}`) }));
        this.reload();
      },
      error: error => {
        this.accepting.delete(order.id);
        if (error?.status === 409) {
          this.toastr.warning(this.translate.instant('HOME.ORDER_CHANGED', { id: order.id }));
          this.reload();
        }
      },
    }));
  }

  count() {
    this.counting = true;
    this.subs.add(this.orders.getStatistics(this.storage.getMerchant()).subscribe({
      next: numbers => {
        this.numbers = numbers;
        this.counting = false;
      },
      error: () => {
        this.numbers = null;
        this.counting = false;
      },
    }));
  }

  /** New orders first, then the ones being prepared. */
  loadQueue() {
    this.fill(this.queue, forkJoin([this.list(QUEUE_SIZE, NEW), this.list(QUEUE_SIZE, PREPARING)])
      .pipe(map(lists => lists.reduce((all, list) => all.concat(list), []))));
  }

  loadRecent() {
    this.fill(this.recent, this.list(10));
  }

  private list(count: number, status?: string): Observable<any[]> {
    return this.orders.getOrders({ count, page: 0, ...(status ? { status } : {}) })
      .pipe(map(answer => asList(answer?.orders)));
  }

  private fill(part: Part, rows: Observable<any[]>) {
    part.loading = true;
    this.subs.add(rows.subscribe({
      next: list => Object.assign(part, { rows: list, loading: false, failed: false }),
      error: () => Object.assign(part, { loading: false, failed: true }),
    }));
  }

  private is(...roles: string[]): boolean {
    const mine = this.storage.getUserRoles() || {};
    return roles.some(role => mine[role]);
  }

  /** Other screens read these from the browser's storage. */
  private rememberStore() {
    this.subs.add(this.users.getUserProfile().subscribe({
      next: user => localStorage.setItem('merchantLanguage', user.defaultLanguage),
      error: () => { },
    }));
    this.subs.add(this.store$.subscribe(store => {
      localStorage.setItem('merchantName', store.name);
      localStorage.setItem('supportedLanguages', JSON.stringify(store.supportedLanguages));
      localStorage.setItem('defaultCountry', store.address?.country);
    }));
  }
}
