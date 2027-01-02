import {
  Component, ElementRef, EventEmitter, HostListener, Input, OnChanges, OnDestroy, OnInit, Output, QueryList,
  SimpleChanges, ViewChild, ViewChildren,
} from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { Subscription } from 'rxjs';
import { timeout } from 'rxjs/operators';

import { ErpService } from '../../services/erp.service';
import { unitLabel, usualPack } from '../../shared/pack-units';
import { keepDraft, readDraft } from './bill-draft';
import { ErpCustomerPickerComponent } from './customer-picker/erp-customer-picker.component';
import { ErpMedicineSearchComponent } from './medicine-search/erp-medicine-search.component';
import { ErpPaymentComponent } from './payment/erp-payment.component';
import { cashPayment, paidBy, paise, Payment, settle } from './payment/payments';

/** How long a sale may take before the cashier is told that it is not confirmed. */
const SALE_ANSWER_MS = 20000;
/** No answer, or only one from a server in between: the sale may have been made. */
const NOT_ANSWERED = [0, 502, 503, 504];
const noPrescription = () => ({ prescriberName: '', prescriberRegistration: '', patientName: '', prescriptionRef: '' });

/**
 * The counter (plan V6.1, V6.2, V6.4): open a session, pick medicines, take payment, close with the cash
 * counted. The open bill is kept in the browser tab, so a reload or another screen does not lose it.
 */
@Component({
  selector: 'ngx-erp-counter',
  templateUrl: './erp-counter.component.html',
  styleUrls: ['../../erp-page.scss', './erp-counter.component.scss'],
  standalone: false,
})
export class ErpCounterComponent implements OnInit, OnChanges, OnDestroy {
  /** The counter is the tab on screen: coming back to it reads the session again. */
  @Input() active = true;
  /** The open session, or null: a cash refund on another tab is paid from it. */
  @Output() sessionChange = new EventEmitter<any>();

  @ViewChild(ErpMedicineSearchComponent) medicineSearch: ErpMedicineSearchComponent;
  @ViewChild(ErpCustomerPickerComponent) customerPicker: ErpCustomerPickerComponent;
  @ViewChild(ErpPaymentComponent) payment: ErpPaymentComponent;
  @ViewChild('prescriber') prescriber: ElementRef<HTMLInputElement>;
  @ViewChild('patient') patient: ElementRef<HTMLInputElement>;
  @ViewChildren('quantity') quantities: QueryList<ElementRef<HTMLInputElement>>;
  @ViewChildren('batchButton') batchButtons: QueryList<ElementRef<HTMLButtonElement>>;

  readonly unitLabel = unitLabel;

  /** The keys of the counter, for the list of shortcuts. */
  readonly keys = [
    { key: 'F2', does: 'SEARCH' }, { key: '↑ ↓', does: 'LINES' }, { key: 'Enter', does: 'ENTER' },
    { key: '+', does: 'STRIPS' }, { key: 'Ctrl+Delete', does: 'REMOVE' }, { key: 'F4', does: 'CUSTOMER' },
    { key: 'F8', does: 'PAY' }, { key: 'Ctrl+Enter', does: 'COMPLETE' }, { key: 'F9', does: 'PRINT' },
  ];

  loading = false;
  session: any = null;
  openFloat = 0;
  counterName = 'Counter 1';
  cart: any[] = [];
  /** The line taken off last, until the cashier puts it back or goes on. */
  removed: { line: any; at: number } = null;
  /** The bill line whose batches are shown. */
  choosingBatch: any = null;
  quote: any = null;
  /** Who the bill is for, or null for a walk-in. */
  customer: any = null;
  payments: Payment[] = [cashPayment()];
  /** The pharmacy sells on credit, as far as is known. */
  creditSales = true;
  rx = noPrescription();
  lastInvoice: any = null;
  /** The sale is being saved: nothing on the bill can change or be sent again until the answer comes. */
  selling = false;
  /** One key per bill: a retry with the same key returns the invoice already made, never a second one. */
  saleKey = this.newSaleKey();
  /** The bill changed and its new price is not here yet: the total on screen is the earlier one. */
  repricing = false;
  /** The sale was sent and never answered: sending it again tells whether it was made. */
  unconfirmed = false;
  /** An earlier try did save this bill, and it was changed since: the message that names the invoice. */
  alreadySaved = '';

  closingCounter = false;
  closing = false;
  countedCash: number = null;

  private pricing: Subscription = null;
  /** Reads only: a sale or a closing that was sent is left to finish, so its bill is put away. */
  private reads = new Subscription();
  /** The bill the price was last asked for. */
  private pricedBill = '';

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  get cashCounted(): boolean {
    return this.countedCash !== null && this.countedCash !== undefined && String(this.countedCash) !== ''
      && +this.countedCash >= 0;
  }

  /** Counted less expected, in rupees: below 0 the drawer is short. */
  get cashDifference(): number {
    return (paise(this.countedCash) - paise(this.session?.expectedCash)) / 100;
  }

  get needsRx(): boolean {
    const scheduled = ['H', 'H1', 'X'];
    return this.cart.some(l => l.prescriptionRequired || scheduled.includes((l.drugSchedule || '').toUpperCase()));
  }

  get paid(): number {
    return paidBy(this.payments);
  }

  get canComplete(): boolean {
    return !this.selling && !this.repricing && !this.unpriced && !!this.quote && !this.blocked && !this.alreadySaved
      && !this.needsCustomer && this.quote.grandTotal > 0 && paise(this.paid) === paise(this.quote.grandTotal);
  }

  /** Something on the bill changed after its price was asked for, such as a quantity still being typed. */
  get unpriced(): boolean {
    return !!this.cart.length && this.billAsked() !== this.pricedBill;
  }

  /** A walk-in cannot buy on account. */
  get needsCustomer(): boolean {
    return !this.customer && this.payments.some(p => p.method === 'CREDIT');
  }

  /** Batches are not switched on, so the counter has no stock to sell. */
  get batchStockOff(): boolean {
    return this.erp.context$?.value?.erpInventoryActive === false;
  }

  /** A line cannot be sold as it is: there is no total to take until it is put right. */
  get blocked(): boolean {
    return this.cart.some((_, i) => this.issue(i));
  }

  /** F2 goes to the medicine search from anywhere on the counter. */
  @HostListener('document:keydown.f2', ['$event'])
  toSearch(event?: Event) {
    if (this.takesKeys(event)) {
      this.medicineSearch?.focus();
    }
  }

  /** F4 goes to the customer. */
  @HostListener('document:keydown.f4', ['$event'])
  toCustomer(event: Event) {
    if (this.takesKeys(event)) {
      this.customerPicker?.focus();
    }
  }

  /** F8 goes to the payment, and so does Enter in the empty search. */
  @HostListener('document:keydown.f8', ['$event'])
  toPayment(event?: Event) {
    if (this.takesKeys(event) && this.cart.length) {
      this.payment?.focus();
    }
  }

  /** F9 prints the last bill. */
  @HostListener('document:keydown.f9', ['$event'])
  printLast(event: KeyboardEvent) {
    if (this.takesKeys(event) && this.lastInvoice && !event.repeat) {
      this.pdf(this.lastInvoice.id, 'thermal');
    }
  }

  /** Ctrl+Enter completes the sale from anywhere on the counter. Held down, it counts once. */
  @HostListener('document:keydown.control.enter', ['$event'])
  completeByKey(event: KeyboardEvent) {
    if (this.takesKeys(event) && !event.repeat) {
      this.complete();
    }
  }

  ngOnInit() {
    this.reads.add(this.erp.getQuietly('/configuration')
      .subscribe(c => this.creditSales = c?.creditSalesEnabled !== false, () => { }));
    this.load();
  }

  ngOnDestroy() {
    this.reads.unsubscribe();
  }

  ngOnChanges(changes: SimpleChanges) {
    if (changes.active && !changes.active.firstChange && this.active) {
      this.load();
    }
  }

  load() {
    const done = () => this.loading = false;
    this.loading = true;
    this.reads.add(this.erp.get('/sales/pos/session').subscribe(s => {
      this.setSession(s.open ? s.session : null);
      done();
    }, done));
  }

  openSession() {
    this.erp.post('/sales/pos/sessions', { counterName: this.counterName, openingFloat: this.openFloat })
      .subscribe(s => this.setSession(s), e => this.error(e));
  }

  /** Asks for the counted cash; the expected cash is read again, as a refund may have changed it. */
  startClosing() {
    this.countedCash = null;
    this.reads.add(this.erp.get('/sales/pos/session').subscribe(s => {
      this.setSession(s.open ? s.session : null);
      this.closingCounter = !!this.session;
    }, e => this.error(e)));
  }

  closeSession() {
    if (this.closing || !this.cashCounted) {
      return;
    }
    this.closing = true;
    this.erp.post(`/sales/pos/sessions/${this.session.id}/close`, { countedCash: +this.countedCash }).subscribe(s => {
      this.closing = false;
      this.closingCounter = false;
      this.toastr.success(this.translate.instant('ERP.SAL.CLOSED', { cash: s.countedCash }));
      this.setSession(null);
    }, e => {
      this.closing = false;
      if (e?.error?.code === 'SESSION_CLOSED') {
        // an earlier try did close it: show the counter as it is
        this.closingCounter = false;
        this.load();
      }
      this.error(e);
    });
  }

  /** Adds a medicine chosen from the list and goes to its quantity. */
  addAndCount(p: any) {
    this.add(p);
    const line = this.cart.findIndex(l => l.productId === p.productId);
    // after the new line is on screen
    setTimeout(() => this.toQuantity(line));
  }

  add(p: any) {
    if (this.removed?.line.productId === p.productId) {
      this.removed = null;
    }
    const existing = this.cart.find(l => l.productId === p.productId);
    if (existing && p.match === 'BARCODE' && existing.unit !== p.saleUnit) {
      this.addPack(existing, p.saleUnit);
    } else if (existing) {
      existing.quantity++;
    } else {
      this.cart.push({ productId: p.productId, name: p.name, quantity: 1, discountPercent: 0,
        batch: null, drugSchedule: p.drugSchedule, prescriptionRequired: p.prescriptionRequired,
        unit: p.saleUnit, units: p.units || [] });
    }
    this.reprice();
  }

  /** The price of a bill line, or null while the one on screen is for another bill. */
  priced(i: number): any {
    const line = this.quote?.lines[i];
    return line?.productId === this.cart[i].productId ? line : null;
  }

  /** Why a line cannot be sold as it is, or nothing. */
  issue(i: number): string {
    const [line, priced] = [this.cart[i], this.priced(i)];
    if (line.missing) {
      return 'INVALID_QUANTITY';
    }
    const gone = priced?.issue === 'INSUFFICIENT_STOCK' && line.batch && !priced.available;
    return gone ? 'BATCH_GONE' : priced?.issue || '';
  }

  /** The MRP of the line's unit in each batch it is priced from, each once: a quantity can span batches. */
  mrps(i: number): number[] {
    const line = this.priced(i);
    // the batches give the MRP of the smallest unit
    const factor = line?.quantity ? line.baseQuantity / line.quantity : 1;
    const all: number[] = (line?.batches || []).map(b => paise(b.mrp * factor) / 100);
    return [...new Set(all)].filter(mrp => mrp > 0);
  }

  /** The batches the line is sold from: the chosen one, else those that expire first. */
  soldFrom(i: number): any[] {
    const { batch } = this.cart[i];
    return batch ? [batch] : this.priced(i)?.batches || [];
  }

  /** Plus after a quantity counts it in strips: 2+ is two strips. */
  packKey(event: KeyboardEvent, line: any) {
    if (event.key !== '+') {
      return;
    }
    event.preventDefault();
    const pack = usualPack(line.units);
    if (pack && line.quantity) {
      line.unit = pack.code;
      this.reprice();
    }
  }

  factor(line: any, unit: string): number {
    return line.units.find(u => u.code === unit)?.factor || 1;
  }

  /** Only digits are a quantity: anything else typed or pasted is left out. */
  typeQuantity(line: any, box: HTMLInputElement) {
    const digits = box.value.replace(/\D/g, '');
    if (box.value !== digits) {
      box.value = digits;
    }
    line.quantity = digits ? +digits : null;
    line.missing = line.missing && !line.quantity;
  }

  /** Up and down go to the same field of the next line, and Ctrl+Delete takes the line off the bill. */
  lineKey(event: KeyboardEvent, i: number) {
    const field = event.target as HTMLElement;
    if (event.key === 'Delete' && event.ctrlKey) {
      event.preventDefault();
      if (!event.repeat) {
        this.remove(i);
      }
    } else if ((event.key === 'ArrowUp' || event.key === 'ArrowDown') && field.tagName !== 'SELECT') {
      event.preventDefault();
      const row = field.closest('tr');
      const next = event.key === 'ArrowUp' ? row.previousElementSibling : row.nextElementSibling;
      const cell = next?.children[field.closest('td').cellIndex];
      const to = cell?.querySelector<HTMLInputElement>('input, button');
      to?.focus();
      to?.select?.();
    }
  }

  /** Sells the line from one batch, or from the one that expires first when there is none chosen. */
  chooseBatch(i: number, batch: any) {
    this.cart[i].batch = batch;
    this.closeBatches(i);
    this.reprice();
  }

  closeBatches(i: number) {
    this.choosingBatch = null;
    this.batchButtons?.get(i)?.nativeElement.focus();
  }

  remove(i: number) {
    this.removed = { line: this.cart.splice(i, 1)[0], at: i };
    this.reprice();
    // the button or field that was used is gone with the line
    setTimeout(() => this.cart.length ? this.toQuantity(Math.min(i, this.cart.length - 1)) : this.toSearch());
  }

  undoRemove() {
    const { line, at } = this.removed;
    this.removed = null;
    this.cart.splice(at, 0, line);
    this.reprice();
    setTimeout(() => this.toQuantity(this.cart.indexOf(line)));
  }

  /** Asks for the price again when the bill is no longer the one that was priced. */
  priceChanges() {
    if (this.unpriced) {
      this.reprice();
    }
  }

  reprice() {
    // drop a price still on its way: it is for the bill as it was
    this.pricing?.unsubscribe();
    this.repricing = false;
    this.cart.forEach(l => l.missing = !(l.quantity > 0));
    this.keepBill();
    if (!this.cart.length) {
      this.quote = null;
      this.unconfirmed = false;
      return;
    }
    if (this.cart.some(l => l.missing)) {
      return;
    }
    this.repricing = true;
    this.pricedBill = this.billAsked();
    const bill = { customerId: this.customer?.id ?? null, lines: this.saleLines() };
    this.pricing = this.erp.postQuietly('/sales/pos/quote', bill).subscribe(q => {
      this.repricing = false;
      this.quote = q;
      if (this.customer && !this.customer.name) {
        this.customer = { ...this.customer, name: q.customerName };
      }
      settle(this.payments, q.grandTotal);
      this.keepBill();
    }, e => {
      // no total is better than the total of an earlier bill
      this.repricing = false;
      this.quote = null;
      this.error(e);
    });
    this.reads.add(this.pricing);
  }

  /** Completes the sale, or goes to what is still missing. It never bills a total that was not on screen. */
  complete() {
    if (this.selling || this.repricing || this.alreadySaved) {
      return;
    }
    if (!this.cart.length) {
      this.toSearch();
    } else if (this.unpriced || !this.quote || this.blocked) {
      if (this.unpriced || !this.quote) {
        this.reprice();
      }
      const line = this.cart.findIndex((_, i) => this.issue(i));
      if (line >= 0) {
        this.toLine(line);
      }
    } else if (this.customerPicker?.adding || this.needsCustomer) {
      this.customerPicker?.focus();
    } else if (this.quote.prescriptionNeeded && !(this.rx.prescriberName.trim() && this.rx.patientName.trim())) {
      (this.rx.prescriberName.trim() ? this.patient : this.prescriber)?.nativeElement.focus();
    } else if (paise(this.paid) !== paise(this.quote.grandTotal)) {
      this.payment?.focusAmount();
    } else {
      this.sell();
    }
  }

  sell() {
    if (!this.canComplete) {
      return;
    }
    this.selling = true;
    const body: any = { idempotencyKey: this.saleKey, sessionId: this.session.id,
      customerId: this.customer?.id ?? null, lines: this.saleLines(),
      payments: this.payments.filter(p => +p.amount > 0) };
    if (this.rx.prescriberName || this.rx.patientName) {
      body.prescription = this.rx;
    }
    this.erp.postQuietly('/sales/pos/sales', body).pipe(timeout({ first: SALE_ANSWER_MS })).subscribe(inv => {
      this.lastInvoice = inv;
      this.toastr.success(this.translate.instant('ERP.SAL.SOLD', { number: inv.number }));
      this.newBill();
      this.load();
    }, e => {
      this.selling = false;
      this.unconfirmed = e?.name === 'TimeoutError' || NOT_ANSWERED.includes(e?.status);
      this.keepBill();
      if (this.unconfirmed) {
        return;
      }
      if (e?.error?.code === 'SALE_KEY_REUSED') {
        // the first try did go through and the bill was changed since: only the cashier can say what to do
        this.alreadySaved = e.error.message;
        return;
      }
      this.error(e);
      if (e?.error?.code === 'SESSION_CLOSED') {
        this.load();
      } else if (e?.status < 500) {
        // refused: a price, the stock or a rule changed since the total on screen
        this.reprice();
      }
    });
  }

  /** The bill is done with: an empty one for the next customer. */
  newBill() {
    this.pricing?.unsubscribe();
    this.selling = this.repricing = this.unconfirmed = false;
    this.alreadySaved = '';
    this.saleKey = this.newSaleKey();
    this.cart = [];
    this.removed = null;
    this.quote = null;
    this.customer = null;
    this.customerPicker?.reset();
    this.payments = [cashPayment()];
    this.rx = noPrescription();
    this.keepBill();
    this.medicineSearch?.clear();
    // once the bill can be used again
    setTimeout(() => this.toSearch());
  }

  /** The bill was saved before it was changed, and the customer buys this one too. */
  sellAsNew() {
    this.alreadySaved = '';
    this.saleKey = this.newSaleKey();
    this.keepBill();
  }

  /** Keeps the bill for a reload of the page or a visit to another screen. */
  keepBill() {
    if (this.session) {
      keepDraft(this.session.id, this.cart.length ? { key: this.saleKey, lines: this.cart,
        customerId: this.customer?.id ?? null, unconfirmed: this.unconfirmed,
        payments: this.payments.map(({ method, amount }) => ({ method, amount })) } : null);
    }
  }

  pdf(invoiceId: number, format: string) {
    this.erp.blob(`/sales/invoices/${invoiceId}/pdf`, { format }).subscribe(b => this.erp.open(b), e => this.error(e));
  }

  /** Goes to what must change on a line that cannot be sold: its batch, or its quantity. */
  private toLine(i: number) {
    if (this.issue(i) === 'BATCH_GONE') {
      this.batchButtons?.get(i)?.nativeElement.focus();
    } else {
      this.toQuantity(i);
    }
  }

  private toQuantity(i: number) {
    const quantity = this.quantities?.get(i)?.nativeElement;
    quantity?.focus();
    quantity?.select();
  }

  /** Whether a key is for the counter: an open drawer, dialog or list of choices comes first. */
  private takesKeys(event?: Event): boolean {
    if (!this.active || !this.session || this.closingCounter || this.selling
      || document.querySelector('.cdk-overlay-backdrop')) {
      return false;
    }
    event?.preventDefault();
    return true;
  }

  /** One line per medicine: a strip scanned onto a line of tablets is counted with them. */
  private addPack(line: any, unit: string) {
    const [had, added] = [this.factor(line, line.unit), this.factor(line, unit)];
    const base = (+line.quantity || 0) * had + added;
    const smaller = had < added ? line.unit : unit;
    const whole = base % this.factor(line, smaller) === 0;
    line.unit = whole ? smaller : line.units[0].code;
    line.quantity = base / this.factor(line, line.unit);
  }

  private setSession(session: any) {
    this.session = session;
    this.sessionChange.emit(session);
    const draft = session && !this.cart.length && readDraft(session.id);
    if (draft) {
      this.saleKey = draft.key;
      this.cart = draft.lines;
      this.customer = draft.customerId ? { id: draft.customerId, name: '' } : null;
      this.payments = draft.payments.map(p => ({ ...p, reference: '' }));
      this.unconfirmed = !!draft.unconfirmed;
      this.reprice();
    }
  }

  private newSaleKey(): string {
    return 'pos-' + Date.now() + '-' + Math.random().toString(36).slice(2);
  }

  private billAsked(): string {
    return JSON.stringify([this.customer?.id ?? null, this.saleLines()]);
  }

  private saleLines() {
    return this.cart.map(l => ({ productId: l.productId, quantity: l.quantity, batchId: l.batch?.id ?? null,
      discountPercent: l.discountPercent, unit: l.unit ?? null }));
  }

  private error(e: any) {
    this.toastr.error(!(e?.status >= 500) && e?.error?.message
      || this.translate.instant(e?.status === 0 ? 'COMMON.NETWORK_ERROR' : 'ERP.FAILED'));
  }
}
