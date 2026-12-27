import {
  Component, ElementRef, EventEmitter, HostListener, Input, OnChanges, OnInit, Output, QueryList, SimpleChanges,
  ViewChild, ViewChildren,
} from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { Subscription } from 'rxjs';

import { ErpService } from '../../services/erp.service';
import { usualPack } from '../../shared/pack-units';
import { ErpCustomerPickerComponent } from './customer-picker/erp-customer-picker.component';
import { ErpMedicineSearchComponent } from './medicine-search/erp-medicine-search.component';

/**
 * The counter (plan V6.1, V6.2, V6.4): open a session, pick medicines, take payment, close with the cash
 * counted. It stays alive while another sales tab is shown, so an open bill is not lost.
 */
@Component({
  selector: 'ngx-erp-counter',
  templateUrl: './erp-counter.component.html',
  styleUrls: ['../../erp-page.scss', './erp-counter.component.scss'],
  standalone: false,
})
export class ErpCounterComponent implements OnInit, OnChanges {
  /** The counter is the tab on screen: coming back to it reads the session again. */
  @Input() active = true;
  /** The open session, or null: a cash refund on another tab is paid from it. */
  @Output() sessionChange = new EventEmitter<any>();

  @ViewChild(ErpMedicineSearchComponent) medicineSearch: ErpMedicineSearchComponent;
  @ViewChild(ErpCustomerPickerComponent) customerPicker: ErpCustomerPickerComponent;
  @ViewChildren('quantity') quantities: QueryList<ElementRef<HTMLInputElement>>;
  @ViewChildren('batchButton') batchButtons: QueryList<ElementRef<HTMLButtonElement>>;

  loading = false;
  session: any = null;
  openFloat = 0;
  counterName = 'Counter 1';
  cart: any[] = [];
  /** The bill line whose batches are shown. */
  choosingBatch: any = null;
  quote: any = null;
  /** Who the bill is for, or null for a walk-in. */
  customer: any = null;
  payments: any[] = [{ method: 'CASH', amount: null, reference: '' }];
  rx = { prescriberName: '', prescriberRegistration: '', patientName: '', prescriptionRef: '' };
  lastInvoice: any = null;
  /** The sale is being saved: nothing on the bill can change or be sent again until the answer comes. */
  selling = false;
  /** One key per bill: a retry with the same key returns the invoice already made, never a second one. */
  saleKey = this.newSaleKey();
  /** The bill changed and its new price is not here yet: the total on screen is the earlier one. */
  repricing = false;

  closingCounter = false;
  closing = false;
  countedCash: number = null;

  private pricing: Subscription = null;

  constructor(public erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  get cashCounted(): boolean {
    return this.countedCash !== null && this.countedCash !== undefined && String(this.countedCash) !== ''
      && +this.countedCash >= 0;
  }

  /** Counted less expected, in rupees: below 0 the drawer is short. */
  get cashDifference(): number {
    return (this.paise(this.countedCash) - this.paise(this.session?.expectedCash)) / 100;
  }

  get needsRx(): boolean {
    const scheduled = ['H', 'H1', 'X'];
    return this.cart.some(l => l.prescriptionRequired || scheduled.includes((l.drugSchedule || '').toUpperCase()));
  }

  get paid(): number {
    return this.payments.reduce((s, p) => s + this.paise(p.amount), 0) / 100;
  }

  get canComplete(): boolean {
    return !this.selling && !this.repricing && !!this.quote && !this.blocked
      && this.paise(this.paid) === this.paise(this.quote.grandTotal);
  }

  /** A line cannot be sold as it is: there is no total to take until it is put right. */
  get blocked(): boolean {
    return !!this.quote?.lines.some(l => l.issue);
  }

  /** F2 goes to the medicine search from anywhere on the counter. */
  @HostListener('document:keydown.f2', ['$event'])
  toSearch(event?: Event) {
    // an open drawer, dialog or list of choices comes first
    if (!this.active || !this.medicineSearch || document.querySelector('.cdk-overlay-backdrop')) {
      return;
    }
    event?.preventDefault();
    this.medicineSearch.focus();
  }

  /** F4 goes to the customer. */
  @HostListener('document:keydown.f4', ['$event'])
  toCustomer(event: Event) {
    if (this.active && this.customerPicker && !document.querySelector('.cdk-overlay-backdrop')) {
      event.preventDefault();
      this.customerPicker.focus();
    }
  }

  ngOnInit() {
    this.load();
  }

  ngOnChanges(changes: SimpleChanges) {
    if (changes.active && !changes.active.firstChange && this.active) {
      this.load();
    }
  }

  load() {
    const done = () => this.loading = false;
    this.loading = true;
    this.erp.get('/sales/pos/session').subscribe(s => {
      this.setSession(s.open ? s.session : null);
      done();
    }, done);
  }

  openSession() {
    this.erp.post('/sales/pos/sessions', { counterName: this.counterName, openingFloat: this.openFloat })
      .subscribe(s => this.setSession(s), e => this.error(e));
  }

  /** Asks for the counted cash; the expected cash is read again, as a refund may have changed it. */
  startClosing() {
    this.countedCash = null;
    this.erp.get('/sales/pos/session').subscribe(s => {
      this.setSession(s.open ? s.session : null);
      this.closingCounter = !!this.session;
    }, e => this.error(e));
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
    setTimeout(() => {
      const quantity = this.quantities?.get(line)?.nativeElement;
      quantity?.focus();
      quantity?.select();
    });
  }

  add(p: any) {
    const existing = this.cart.find(l => l.productId === p.productId);
    if (existing && p.match === 'BARCODE' && existing.unit !== p.saleUnit) {
      this.addPack(existing, p.saleUnit);
    } else if (existing) {
      existing.quantity++;
    } else {
      this.cart.push({ productId: p.productId, name: p.name, quantity: 1, discountPercent: 0, available: p.available,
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

  /** The MRP of the line's unit in each batch it is priced from, each once: a quantity can span batches. */
  mrps(i: number): number[] {
    const line = this.priced(i);
    // the batches give the MRP of the smallest unit
    const factor = line?.quantity ? line.baseQuantity / line.quantity : 1;
    const all: number[] = (line?.batches || []).map(b => this.paise(b.mrp * factor) / 100);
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

  /** How many of the line's unit its stock holds. */
  mostOf(l: any): number {
    return Math.floor((l.batch ? l.batch.available : l.available) / this.factor(l, l.unit));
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
    this.cart.splice(i, 1);
    this.reprice();
  }

  reprice() {
    // drop a price still on its way: it is for the bill as it was
    this.pricing?.unsubscribe();
    this.repricing = false;
    if (!this.cart.length) {
      this.quote = null;
      return;
    }
    this.repricing = true;
    const bill = { customerId: this.customer?.id ?? null, lines: this.saleLines() };
    this.pricing = this.erp.post('/sales/pos/quote', bill).subscribe(q => {
      this.repricing = false;
      this.quote = q;
      if (this.payments.length === 1) {
        this.payments[0].amount = q.grandTotal;
      }
    }, e => {
      // no total is better than the total of an earlier bill
      this.repricing = false;
      this.quote = null;
      this.error(e);
    });
  }

  addPayment() {
    this.payments.push({ method: 'UPI', amount: null, reference: '' });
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
    this.erp.post('/sales/pos/sales', body).subscribe(inv => {
      this.selling = false;
      this.saleKey = this.newSaleKey();
      this.lastInvoice = inv;
      this.toastr.success(this.translate.instant('ERP.SAL.SOLD', { number: inv.number }));
      this.cart = [];
      this.quote = null;
      this.customer = null;
      this.customerPicker?.reset();
      this.payments = [{ method: 'CASH', amount: null, reference: '' }];
      this.rx = { prescriberName: '', prescriberRegistration: '', patientName: '', prescriptionRef: '' };
      this.load();
      this.medicineSearch?.clear();
      // ready for the next customer, once the bill can be used again
      setTimeout(() => this.toSearch());
    }, e => {
      this.selling = false;
      if (e?.error?.code === 'SALE_KEY_REUSED') {
        // the first try did go through and the bill was changed since: the message names that invoice,
        // and only a further press sells the changed bill
        this.saleKey = this.newSaleKey();
      }
      this.error(e);
    });
  }

  pdf(invoiceId: number, format: string) {
    this.erp.blob(`/sales/invoices/${invoiceId}/pdf`, { format }).subscribe(b => this.erp.open(b), e => this.error(e));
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
  }

  private newSaleKey(): string {
    return 'pos-' + Date.now() + '-' + Math.random().toString(36).slice(2);
  }

  private paise(rupees: any): number {
    return Math.round((+rupees || 0) * 100);
  }

  private saleLines() {
    return this.cart.map(l => ({ productId: l.productId, quantity: l.quantity, batchId: l.batch?.id ?? null,
      discountPercent: l.discountPercent, unit: l.unit ?? null }));
  }

  private error(e: any) {
    this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED'));
  }
}
