import {
  ChangeDetectorRef, Component, ContentChild, ElementRef, EventEmitter, Input, OnDestroy, OnInit, Output, TemplateRef,
  ViewChild,
} from '@angular/core';
import { Observable, of, Subject, Subscription, timer } from 'rxjs';
import { catchError, map, switchMap } from 'rxjs/operators';

import { asList } from '../../shared/utils/as-list';

const nameOf = (item: any): string => item?.name ?? '';

let nextId = 0;

/**
 * A text box that offers matches while the user types: arrows move, Enter chooses, Esc closes, Tab goes on
 * to the next field. The list lies over the page, so no table or card cuts it off, and an answer to an
 * earlier text is never shown.
 *
 * Normally one of the matches must be chosen. With `free` the text itself is the value and the matches are
 * only suggestions. With `addKey` a search that finds nothing offers to add the typed name.
 * An `<ng-template let-item>` inside the element draws a match.
 */
@Component({
  selector: 'ngx-erp-combobox',
  templateUrl: './erp-combobox.component.html',
  styleUrls: ['./erp-combobox.component.scss'],
  standalone: false,
})
export class ErpComboboxComponent implements OnInit, OnDestroy {
  /** Already translated; the name of the field for screen readers. */
  @Input() label = '';
  @Input() placeholder = '';
  @Input() size: 'tiny' | 'small' | 'medium' = 'medium';
  /** Finds the matches of a text. */
  @Input() find: (q: string) => Observable<any[]>;
  @Input() textOf: (item: any) => string = nameOf;
  @Input() minLetters = 2;
  @Input() pause = 250;
  @Input() free = false;
  /** Translation key of the "add" choice, with the typed text as `name`; none when the user may not add. */
  @Input() addKey: string = null;
  @Output() picked = new EventEmitter<any>();
  @Output() typed = new EventEmitter<string>();
  @Output() add = new EventEmitter<string>();

  @ContentChild(TemplateRef) row: TemplateRef<any>;
  @ViewChild('box', { static: true, read: ElementRef }) box: ElementRef<HTMLInputElement>;

  readonly listId = `erp-matches-${++nextId}`;
  text = '';
  found: any[] = [];
  highlighted = -1;
  open = false;
  /** Text was left in the box that is none of the matches. */
  unmatched = false;
  state: 'idle' | 'loading' | 'ready' | 'failed' = 'idle';

  private chosen: any = null;
  private focused = false;
  /** The text to look for; null drops a search that is still running. */
  private readonly searches = new Subject<string | null>();
  private sub: Subscription;

  constructor(private cdr: ChangeDetectorRef) { }

  get canAdd(): boolean {
    return !!this.addKey && this.state === 'ready' && !this.found.length;
  }

  /** Suggestions that do not exist need no message where any text will do. */
  get showList(): boolean {
    return this.open && !(this.free && !this.found.length && this.state !== 'loading');
  }

  get listWidth(): number {
    return this.box.nativeElement.offsetWidth;
  }

  /** The chosen record; its text is shown until another is searched. */
  @Input() set selected(value: any) {
    this.chosen = value ?? null;
    if (value) {
      // chosen elsewhere, as by the "add" form: focus came back to the box before and began a search
      this.open = false;
      this.searches.next(null);
      this.text = this.textOf(value);
      this.unmatched = false;
    } else if (!this.unmatched) {
      this.text = '';
    }
  }

  /** The value of a `free` box. */
  @Input() set value(text: string) {
    this.text = text ?? '';
  }

  ngOnInit() {
    this.sub = this.searches.pipe(
      switchMap(q => q == null || q.length < this.minLetters ? of(null) : timer(this.pause).pipe(
        switchMap(() => this.find(q)),
        map(found => ({ found: asList(found), failed: false })),
        catchError(() => of({ found: [], failed: true })),
      )),
    ).subscribe(answer => {
      this.found = answer?.found ?? [];
      this.state = answer == null ? 'idle' : answer.failed ? 'failed' : 'ready';
      this.open = answer != null && this.focused;
      this.highlighted = this.free ? -1 : this.found.length || this.canAdd ? 0 : -1;
      this.cdr.markForCheck();
    });
  }

  ngOnDestroy() {
    this.sub?.unsubscribe();
  }

  focus() {
    this.box.nativeElement.focus();
  }

  onFocus() {
    this.focused = true;
    if (this.chosen) {
      this.box.nativeElement.select();
    } else if (this.text || !this.minLetters) {
      this.search();
    }
  }

  type(text: string) {
    this.text = text;
    this.unmatched = false;
    this.typed.emit(text);
    this.search();
  }

  search() {
    const q = this.text.trim();
    this.found = [];
    this.highlighted = -1;
    this.state = q.length < this.minLetters ? 'idle' : 'loading';
    this.open = q.length >= this.minLetters;
    this.searches.next(q);
  }

  key(event: KeyboardEvent) {
    // these keys first belong to a keyboard that is still composing a letter, as Indian ones do
    if (event.isComposing) {
      return;
    }
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();
      if (!this.open) {
        this.search();
        return;
      }
      const n = this.found.length || (this.canAdd ? 1 : 0);
      const from = this.highlighted < 0 && event.key === 'ArrowUp' ? 0 : this.highlighted;
      this.highlighted = n ? (from + (event.key === 'ArrowDown' ? 1 : -1) + n) % n : -1;
      setTimeout(() => document.getElementById(`${this.listId}-${this.highlighted}`)
        ?.scrollIntoView({ block: 'nearest' }));
    } else if (event.key === 'Enter' && this.open && this.highlighted >= 0) {
      event.preventDefault();
      if (this.found.length) {
        this.pick(this.found[this.highlighted]);
      } else {
        this.addTyped();
      }
    } else if (event.key === 'Escape' && this.open) {
      event.preventDefault();
      this.open = false;
    }
  }

  pick(item: any) {
    this.text = this.textOf(item);
    this.unmatched = false;
    this.open = false;
    this.picked.emit(item);
  }

  addTyped() {
    this.open = false;
    this.add.emit(this.text.trim());
  }

  /** Leaving without a choice keeps the earlier one, or says that the text is no record yet. */
  leave() {
    this.focused = false;
    this.open = false;
    if (this.free) {
      return;
    }
    if (this.chosen) {
      this.text = this.textOf(this.chosen);
    } else {
      this.unmatched = !!this.text.trim();
    }
  }
}
