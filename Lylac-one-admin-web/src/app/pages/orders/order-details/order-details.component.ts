import { Component, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { NbDialogService } from '@nebular/theme';
import { TranslateService } from '@ngx-translate/core';
import { Subscription } from 'rxjs';

import { asList } from '../../shared/utils/as-list';
import { orderStatusTone } from '../../shared/utils/order-status';
import { StorageService } from '../../shared/services/storage.service';
import { OrderEditComponent } from '../order-edit/order-edit.component';
import { OrderInvoiceComponent } from '../order-invoice/order-invoice';
import { OrdersService } from '../services/orders.service';

/** One order: what to pack first, then whom it is for, then what happened to it. */
@Component({
  selector: 'ngx-order-details',
  templateUrl: './order-details.component.html',
  styleUrls: ['./order-details.component.scss'],
  standalone: false,
})
export class OrderDetailsComponent implements OnInit, OnDestroy {
  readonly tone = orderStatusTone;

  id: string;
  /** Only for the platform admin, who can open an order of any store. */
  store: string;
  order: any;
  history: any[] = [];
  payments: any[] = [];
  loading = true;
  failed = false;
  notFound = false;
  editing = false;
  nextStatus = '';
  comment = '';

  @ViewChild(OrderEditComponent) edit: OrderEditComponent;

  private subs = new Subscription();

  constructor(
    private orders: OrdersService,
    private route: ActivatedRoute,
    private router: Router,
    private dialogs: NbDialogService,
    private translate: TranslateService,
    private storage: StorageService,
  ) { }

  /** DELIVERY or PICKUP, which checkout keeps as an order attribute. */
  get deliveryMethod(): string {
    return asList(this.order?.attributes).find(attribute => attribute.key === 'deliveryMethod')?.value || '';
  }

  /** When the order was placed; `datePurchased` has the day only. */
  get placedAt(): Date | null {
    const first = this.history[0]?.date || this.order?.datePurchased;
    return first ? new Date(first) : null;
  }

  ngOnInit() {
    this.subs.add(this.route.paramMap.subscribe(params => {
      const id = params.get('id');
      if (!id) {
        this.openStoredOrder();
        return;
      }
      this.id = id;
      this.store = this.storage.getUserRoles()?.isSuperadmin ? this.route.snapshot.queryParamMap.get('store') : null;
      this.order = null;
      this.load();
    }));
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  load() {
    const id = this.id;
    this.loading = true;
    this.failed = this.notFound = false;
    this.subs.add(this.orders.getOrderDetails(id, this.store).subscribe({
      next: order => {
        if (id === this.id) {
          this.order = order;
          this.loading = false;
          this.loadHistory();
          this.loadPayments();
        }
      },
      error: error => {
        this.loading = false;
        this.notFound = error?.status === 404 || error?.status === 400;
        this.failed = !this.notFound;
      },
    }));
  }

  loadHistory() {
    this.subs.add(this.orders.getHistory(this.id, this.store).subscribe({
      next: list => this.history = asList(list),
      error: () => this.history = [],
    }));
  }

  /** The words for a code of the API, or the code itself when there are none. */
  label(prefix: string, code: string): string {
    const key = `${prefix}.${code}`;
    const text = this.translate.instant(key);
    return text === key ? code : text;
  }

  maker(item: any): string {
    return [item.product?.manufacturer?.description?.name, item.sku].filter(Boolean).join(' · ');
  }

  person(address: any): string {
    return [address?.firstName, address?.lastName].filter(Boolean).join(' ');
  }

  place(address: any): string {
    return [address?.city, address?.stateProvince || address?.provinceName, address?.postalCode].filter(Boolean).join(', ');
  }

  changeStatus() {
    this.subs.add(this.orders.addHistory(this.id,
      { status: this.nextStatus, comments: this.comment, date: new Date().toISOString().slice(0, 10) }, this.store)
      .subscribe(() => {
        this.nextStatus = this.comment = '';
        this.load();
      }));
  }

  onEdited() {
    this.editing = false;
    this.load();
  }

  showInvoice() {
    this.dialogs.open(OrderInvoiceComponent, { context: { orderData: this.order } });
  }

  private loadPayments() {
    this.subs.add(this.orders.getTransactions(this.id, this.store).subscribe({
      next: list => this.payments = asList(list),
      error: () => this.payments = [],
    }));
  }

  /** The address without an id is the old one, which kept the order in the browser's storage. */
  private openStoredOrder() {
    const stored = localStorage.getItem('orderID');
    this.router.navigate(stored ? ['/pages/orders/order-details', stored] : ['/pages/orders/order-list'],
      { replaceUrl: true });
  }
}
