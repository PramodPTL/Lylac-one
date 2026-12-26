import { Component, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { NbDialogService } from '@nebular/theme';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { of, Subscription } from 'rxjs';
import { filter, switchMap, tap } from 'rxjs/operators';

import { asList } from '../../shared/utils/as-list';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { OrderStep, orderSteps, orderStatusTone } from '../../shared/utils/order-status';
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
  steps: OrderStep[] = [];
  history: any[] = [];
  payments: any[] = [];
  loading = true;
  failed = false;
  notFound = false;
  editing = false;
  /** Kept with the next step, for the staff only. */
  note = '';
  moving = false;

  @ViewChild(OrderEditComponent) edit: OrderEditComponent;

  private subs = new Subscription();

  constructor(
    private orders: OrdersService,
    private route: ActivatedRoute,
    private router: Router,
    private dialogs: NbDialogService,
    private translate: TranslateService,
    private storage: StorageService,
    private confirm: ConfirmService,
    private toastr: ToastrService,
  ) { }

  /** DELIVERY or PICKUP, which checkout keeps as an order attribute. */
  get deliveryMethod(): string {
    return asList(this.order?.attributes).find(attribute => attribute.key === 'deliveryMethod')?.value || '';
  }

  /** When the order was placed; `datePurchased` has the day only. */
  get placedAt(): Date | null {
    const first = this.history[0]?.date || this.order?.datePurchased;
    return first ? this.asDate(first) : null;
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
          this.steps = orderSteps(order.orderStatus, order.nextStatuses, this.deliveryMethod);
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

  asDate(value: string): Date | null {
    const date = new Date(value);
    return isNaN(date.getTime()) ? null : date;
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

  take(step: OrderStep) {
    const go = step.confirm
      ? this.confirm.ask({
        heading: 'ORDER_STEP.ASK', text: step.confirm, confirm: step.label, params: { id: this.id },
        cancel: 'ORDER_STEP.NOT_NOW', danger: step.look === 'danger',
      })
      : of(true);
    this.subs.add(go.pipe(
      filter(yes => yes),
      tap(() => this.moving = true),
      switchMap(() => this.orders.addHistory(this.id,
        { status: step.status, comments: this.note.trim(), date: new Date().toISOString().slice(0, 10) }, this.store)),
    ).subscribe({
      next: () => {
        this.moving = false;
        this.note = '';
        this.toastr.success(this.translate.instant('ORDER_STEP.DONE',
          { id: this.id, status: this.label('ORDER_STATUS', step.status) }));
        this.load();
      },
      error: error => {
        this.moving = false;
        if (error?.status === 409) {
          this.toastr.warning(this.translate.instant('ORDER_STEP.CHANGED'));
          this.load();
        }
      },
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
