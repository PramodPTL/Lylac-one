import {
  ChangeDetectionStrategy, ChangeDetectorRef, Component, ElementRef, EventEmitter, Input, OnDestroy, OnInit, Output,
  ViewChild,
} from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { of, Subject, Subscription, timer } from 'rxjs';
import { catchError, map, switchMap } from 'rxjs/operators';

import { ErpService } from '../../../services/erp.service';

const MIN_LETTERS = 2;
const TYPING_PAUSE_MS = 200;

/** Who the bill is for: a walk-in customer until one is found by name or phone, or added. */
@Component({
  selector: 'ngx-erp-customer-picker',
  templateUrl: './erp-customer-picker.component.html',
  styleUrls: ['./erp-customer-picker.component.scss'],
  changeDetection: ChangeDetectionStrategy.OnPush,
  standalone: false,
})
export class ErpCustomerPickerComponent implements OnInit, OnDestroy {
  /** The chosen customer, or null for a walk-in. */
  @Input() customer: any = null;
  @Output() customerChange = new EventEmitter<any>();

  @ViewChild('box') box: ElementRef<HTMLInputElement>;
  @ViewChild('remove') removeButton: ElementRef<HTMLButtonElement>;
  @ViewChild('newName') newName: ElementRef<HTMLInputElement>;

  text = '';
  found: any[] = [];
  highlighted = -1;
  state: 'idle' | 'loading' | 'ready' | 'failed' = 'idle';

  /** The customer being added, while the form is open. */
  adding: { name: string; phone: string } = null;
  saving = false;

  private readonly searches = new Subject<string>();
  private searching: Subscription = null;

  constructor(private erp: ErpService, private toastr: ToastrService, private translate: TranslateService,
    private cdr: ChangeDetectorRef, private host: ElementRef<HTMLElement>) { }

  get query(): string {
    return this.text.trim();
  }

  get canAdd(): boolean {
    return this.erp.can('customers.manage');
  }

  ngOnInit() {
    // a newer search, or an empty one, cancels the one on its way
    this.searching = this.searches.pipe(
      switchMap(q => q.length < MIN_LETTERS ? of(null) : timer(TYPING_PAUSE_MS).pipe(
        switchMap(() => this.erp.getQuietly('/sales/customers', { q })),
        map(found => ({ found: (found || []).filter(c => !c.walkIn && c.active !== false), failed: false })),
        catchError(() => of({ found: [], failed: true })),
      )),
    ).subscribe(answer => {
      if (answer) {
        this.found = answer.found;
        this.state = answer.failed ? 'failed' : 'ready';
        this.highlighted = answer.found.length ? 0 : -1;
        this.cdr.markForCheck();
      }
    });
  }

  ngOnDestroy() {
    this.searching?.unsubscribe();
  }

  focus() {
    (this.newName || this.box || this.removeButton)?.nativeElement.focus();
  }

  /** Back to an empty box, for the next bill. */
  reset() {
    this.adding = null;
    this.clear();
  }

  typed() {
    this.found = [];
    this.highlighted = -1;
    this.state = this.query.length < MIN_LETTERS ? 'idle' : 'loading';
    this.searches.next(this.query);
  }

  /** Text left without a choice is emptied: the bill is for a walk-in, and the box must not say otherwise. */
  onFocusOut(event: FocusEvent) {
    if (!this.host.nativeElement.contains(event.relatedTarget as Node)) {
      this.clear();
    }
  }

  onKey(event: KeyboardEvent) {
    if (event.isComposing || event.ctrlKey) {
      return;
    }
    if ((event.key === 'ArrowDown' || event.key === 'ArrowUp') && this.found.length) {
      event.preventDefault();
      const step = event.key === 'ArrowDown' ? 1 : -1;
      this.highlighted = (this.highlighted + step + this.found.length) % this.found.length;
      setTimeout(() => this.host.nativeElement.querySelector('.highlighted')?.scrollIntoView({ block: 'nearest' }));
    } else if (event.key === 'Enter') {
      event.preventDefault();
      if (!event.repeat && this.found[this.highlighted]) {
        this.choose(this.found[this.highlighted]);
      }
    } else if (event.key === 'Escape') {
      this.clear();
    }
  }

  choose(customer: any) {
    this.reset();
    this.customer = customer;
    this.customerChange.emit(customer);
    // the box and the chosen customer take each other's place: keep the keyboard here
    setTimeout(() => (this.removeButton || this.box)?.nativeElement.focus());
  }

  /** Opens the form with what was typed: a number goes to the phone, anything else to the name. */
  startAdding() {
    const phone = /^[+\d][\d\s-]*$/.test(this.query);
    this.adding = { name: phone ? '' : this.query, phone: phone ? this.query : '' };
    this.clear();
    setTimeout(() => this.newName?.nativeElement.focus());
  }

  save() {
    const name = this.adding?.name.trim();
    if (this.saving || !name) {
      return;
    }
    this.saving = true;
    this.erp.post('/sales/customers', { name, phone: this.adding.phone.trim() || null }).subscribe(customer => {
      this.saving = false;
      this.choose(customer);
      this.cdr.markForCheck();
    }, e => {
      this.saving = false;
      this.toastr.error(e?.error?.message || this.translate.instant('ERP.FAILED'));
      this.cdr.markForCheck();
    });
  }

  customerId(_: number, c: any): number {
    return c.id;
  }

  private clear() {
    this.text = '';
    this.typed();
    this.cdr.markForCheck();
  }
}
