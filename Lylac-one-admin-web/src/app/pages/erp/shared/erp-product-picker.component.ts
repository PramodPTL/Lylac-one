import {
  ChangeDetectorRef, Component, EventEmitter, Input, OnDestroy, OnInit, Output,
} from '@angular/core';
import { of, Subject, Subscription, timer } from 'rxjs';
import { catchError, map, switchMap } from 'rxjs/operators';

import { asList } from '../../shared/utils/as-list';
import { ErpService } from '../services/erp.service';

const MIN_LETTERS = 2;
const TYPING_PAUSE_MS = 250;
const MATCHES = 20;

let nextId = 0;

/**
 * Chooses one of the branch's products by searching its SKU or name (ADR 0050). It replaces lists of
 * every product, which stopped at the first 100: the search asks the API for the best 20 matches.
 */
@Component({
  selector: 'ngx-erp-product-picker',
  template: `
    <div class="picker" (focusout)="leave($event)">
      <input nbInput [fieldSize]="size" type="search" role="combobox" autocomplete="off"
        [attr.aria-label]="label" [attr.aria-expanded]="open" [attr.aria-controls]="listId"
        [attr.aria-activedescendant]="highlighted >= 0 ? listId + '-' + highlighted : null"
        [placeholder]="placeholder" [value]="text" (input)="type($any($event.target).value)"
        (keydown)="key($event)" (focus)="text && search()">
      <ul *ngIf="open" class="matches" role="listbox" [id]="listId">
        <li *ngIf="state === 'loading'" class="note">{{ 'UI.LOADING' | translate }}</li>
        <li *ngIf="state === 'failed'" class="note">{{ 'UI.LOAD_FAILED' | translate }}</li>
        <li *ngIf="state === 'ready' && !found.length" class="note">{{ 'ERP.NO_MATCH' | translate }}</li>
        <li *ngFor="let p of found; let i = index" role="option" [id]="listId + '-' + i"
          [class.active]="i === highlighted" [attr.aria-selected]="i === highlighted"
          (mousedown)="$event.preventDefault()"
          (click)="pick(p)">{{ p.sku }} · {{ p.name }}</li>
      </ul>
    </div>
  `,
  styles: [`
    :host { display: block; }
    .picker { position: relative; }
    .matches {
      position: absolute; z-index: 20; left: 0; right: 0; max-height: 16rem; overflow-y: auto; margin: 0.25rem 0 0;
      padding: 0.25rem 0; list-style: none; background: var(--ly-color-surface);
      border: 1px solid var(--ly-color-border); border-radius: 0.375rem;
    }
    .matches li { padding: 0.375rem 0.625rem; cursor: pointer; }
    .matches li.active, .matches li:hover { background: var(--ly-color-neutral-bg); }
    .matches li.note { cursor: default; color: var(--ly-color-text-muted); }
  `],
  standalone: false,
})
export class ErpProductPickerComponent implements OnInit, OnDestroy {
  /** Already translated; the name of the field for screen readers. */
  @Input() label = '';
  @Input() placeholder = '';
  @Input() size: 'tiny' | 'small' | 'medium' = 'small';
  @Output() picked = new EventEmitter<any>();

  readonly listId = `erp-product-matches-${++nextId}`;
  text = '';
  found: any[] = [];
  highlighted = -1;
  open = false;
  state: 'idle' | 'loading' | 'ready' | 'failed' = 'idle';

  private readonly searches = new Subject<string>();
  private sub: Subscription;

  constructor(private erp: ErpService, private cdr: ChangeDetectorRef) { }

  /** The chosen product, shown as "SKU · name" until another is searched. */
  @Input() set product(value: any) {
    this.text = value ? `${value.sku} · ${value.name}` : '';
  }

  ngOnInit() {
    this.sub = this.searches.pipe(
      switchMap(q => q.length < MIN_LETTERS ? of(null) : timer(TYPING_PAUSE_MS).pipe(
        switchMap(() => this.erp.getQuietly('/catalog/products',
          { q, count: String(MATCHES), sort: 'name', direction: 'asc' })),
        map(found => ({ found: asList(found), failed: false })),
        catchError(() => of({ found: [], failed: true })),
      )),
    ).subscribe(answer => {
      this.found = answer?.found ?? [];
      this.state = answer == null ? 'idle' : answer.failed ? 'failed' : 'ready';
      this.open = answer != null;
      this.highlighted = this.found.length ? 0 : -1;
      this.cdr.markForCheck();
    });
  }

  ngOnDestroy() {
    this.sub?.unsubscribe();
  }

  type(text: string) {
    this.text = text;
    this.search();
  }

  search() {
    const q = this.text.trim();
    this.state = q.length < MIN_LETTERS ? 'idle' : 'loading';
    this.open = q.length >= MIN_LETTERS;
    this.searches.next(q);
  }

  key(event: KeyboardEvent) {
    if (!this.open) {
      return;
    }
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();
      const step = event.key === 'ArrowDown' ? 1 : -1;
      const n = this.found.length;
      this.highlighted = n ? (this.highlighted + step + n) % n : -1;
    } else if (event.key === 'Enter' && this.highlighted >= 0) {
      event.preventDefault();
      this.pick(this.found[this.highlighted]);
    } else if (event.key === 'Escape') {
      event.preventDefault();
      this.open = false;
    }
  }

  pick(product: any) {
    this.text = `${product.sku} · ${product.name}`;
    this.open = false;
    this.picked.emit(product);
  }

  leave(event: FocusEvent) {
    const next = event.relatedTarget as Node | null;
    if (!next || !(event.currentTarget as HTMLElement).contains(next)) {
      this.open = false;
    }
  }
}
