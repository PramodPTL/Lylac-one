import {
  AfterViewInit, ChangeDetectionStrategy, ChangeDetectorRef, Component, ElementRef, EventEmitter, OnDestroy, OnInit,
  Output, ViewChild,
} from '@angular/core';
import { of, Subject, Subscription, timer } from 'rxjs';
import { catchError, map, switchMap } from 'rxjs/operators';

import { ErpService } from '../../../services/erp.service';

/** Shorter text would match most of the shop. */
const MIN_LETTERS = 2;
/** How long typing must stop before the search is sent. */
const TYPING_PAUSE_MS = 200;

/**
 * Finds a medicine while the cashier types. The suggestions belong to the text in the box only once
 * `state` is 'ready': until then Enter never picks one, unless it turns out to be the exact SKU or barcode.
 * The API puts the best match first.
 */
@Component({
  selector: 'ngx-erp-medicine-search',
  templateUrl: './erp-medicine-search.component.html',
  styleUrls: ['./erp-medicine-search.component.scss'],
  changeDetection: ChangeDetectionStrategy.OnPush,
  standalone: false,
})
export class ErpMedicineSearchComponent implements OnInit, AfterViewInit, OnDestroy {
  /** A suggestion was chosen from the list. */
  @Output() picked = new EventEmitter<any>();
  /** A barcode was scanned, or an exact SKU entered faster than the list could open: the cursor stays here. */
  @Output() scanned = new EventEmitter<any>();
  /** Enter on an empty box: there is no more to add. */
  @Output() finished = new EventEmitter<void>();

  @ViewChild('box') box: ElementRef<HTMLInputElement>;

  text = '';
  found: any[] = [];
  highlighted = -1;
  open = false;
  state: 'idle' | 'loading' | 'ready' | 'failed' = 'idle';
  failure = '';

  /** Enter was pressed before the answer: add the medicine only if its SKU or barcode is exactly the text. */
  private enterWaiting = false;
  private readonly searches = new Subject<{ q: string; wait: number }>();
  private searching: Subscription = null;

  constructor(private erp: ErpService, private cdr: ChangeDetectorRef, private host: ElementRef<HTMLElement>) { }

  get query(): string {
    return this.text.trim();
  }

  ngOnInit() {
    // a newer search, or an empty one, cancels the one on its way
    this.searching = this.searches.pipe(
      switchMap(({ q, wait }) => q.length < MIN_LETTERS ? of(null) : timer(wait).pipe(
        switchMap(() => this.erp.getQuietly('/sales/pos/products', { q })),
        map(found => ({ found: found || [], error: null })),
        catchError(error => of({ found: [], error })),
      )),
    ).subscribe(answer => answer && this.show(answer.found, answer.error));
  }

  /** The box is on screen only while the counter can sell: the cashier can type at once. */
  ngAfterViewInit() {
    this.focus();
  }

  ngOnDestroy() {
    this.searching?.unsubscribe();
  }

  focus() {
    this.box?.nativeElement.focus();
    this.box?.nativeElement.select();
  }

  clear() {
    this.text = '';
    this.typed();
    this.cdr.markForCheck();
  }

  typed() {
    this.search(TYPING_PAUSE_MS);
  }

  retry() {
    this.search(0);
    this.focus();
  }

  onFocus() {
    this.open = this.state !== 'idle';
  }

  onFocusOut(event: FocusEvent) {
    if (!this.host.nativeElement.contains(event.relatedTarget as Node)) {
      this.open = false;
      this.enterWaiting = false;
    }
  }

  onKey(event: KeyboardEvent) {
    // Enter and the arrows first belong to a keyboard that is still composing a letter, as Indian ones do
    // Ctrl+Enter completes the sale: it must not add a medicine
    if (event.isComposing || event.ctrlKey) {
      return;
    }
    switch (event.key) {
      case 'ArrowDown':
      case 'ArrowUp':
        event.preventDefault();
        this.move(event.key === 'ArrowDown' ? 1 : -1);
        break;
      case 'Enter':
        event.preventDefault();
        if (!event.repeat) {
          this.enter();
        }
        break;
      case 'Escape':
        if (this.open) {
          this.open = false;
          this.enterWaiting = false;
        } else {
          this.clear();
        }
        break;
    }
  }

  pick(p: any) {
    if (p && p.available > 0) {
      this.clear();
      // after a scan the next one must not land in a quantity box
      (p.match === 'BARCODE' ? this.scanned : this.picked).emit(p);
    }
  }

  /** The price of the unit the medicine will be billed in: a strip, a tablet. */
  unitPrice(p: any): number {
    return p.price * (p.units?.find(u => u.code === p.saleUnit)?.factor || 1);
  }

  /** The generic name, brand or composition: the one that matched the text, else the first there is. */
  about(p: any): string {
    const known = [p.genericName, p.brand, p.composition].filter(Boolean);
    return known.find(k => k.toLowerCase().includes(this.query.toLowerCase())) || known[0] || '';
  }

  /** The name in three parts, the middle one being the letters that were typed. */
  parts(name: string): string[] {
    const at = name.toLowerCase().indexOf(this.query.toLowerCase());
    const end = at + this.query.length;
    return at < 0 ? [name, '', ''] : [name.slice(0, at), name.slice(at, end), name.slice(end)];
  }

  productId(_: number, p: any): number {
    return p.productId;
  }

  private search(wait: number) {
    const q = this.query;
    this.enterWaiting = false;
    this.highlighted = -1;
    if (q.length < MIN_LETTERS) {
      this.state = 'idle';
      this.found = [];
      this.open = false;
    } else {
      this.state = 'loading';
      this.open = true;
    }
    this.searches.next({ q, wait });
  }

  private enter() {
    if (!this.query) {
      this.finished.emit();
    } else if (this.state === 'loading') {
      this.search(0);
      this.enterWaiting = true;
    } else if (this.state === 'failed') {
      this.retry();
    } else if (!this.open) {
      this.open = this.state === 'ready';
    } else {
      this.pick(this.found[this.highlighted]);
    }
  }

  private move(step: number) {
    if (this.state !== 'ready' || !this.found.length) {
      return;
    }
    if (this.open) {
      this.highlighted = (Math.max(this.highlighted, step > 0 ? -1 : 0) + step + this.found.length) % this.found.length;
    }
    this.open = true;
    setTimeout(() => this.host.nativeElement.querySelector('.highlighted')?.scrollIntoView({ block: 'nearest' }));
  }

  private show(found: any[], error: any) {
    const entered = this.enterWaiting;
    this.enterWaiting = false;
    this.found = found;
    this.state = error ? 'failed' : 'ready';
    this.failure = error?.status === 403 ? 'COMMON.NOT_ALLOWED' : 'UI.LOAD_FAILED';
    this.highlighted = found.findIndex(p => p.available > 0);
    const exact = entered && found.find(p => (p.match === 'BARCODE' || p.match === 'SKU') && p.available > 0);
    if (exact) {
      this.clear();
      this.scanned.emit(exact);
    }
    this.cdr.markForCheck();
  }
}
