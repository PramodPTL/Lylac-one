import { Component, EventEmitter, Input, OnChanges, OnDestroy, OnInit, Output } from '@angular/core';
import { Observable, of, Subject, Subscription } from 'rxjs';
import { catchError, debounceTime, map, switchMap } from 'rxjs/operators';

import { StorageService } from '../../shared/services/storage.service';
import { asList } from '../../shared/utils/as-list';
import { StoreService } from '../../store-management/services/store.service';

let nextId = 0;

/** Lets the platform admin choose a store by typing part of its name; others see nothing. */
@Component({
  selector: 'ngx-store-autocomplete',
  templateUrl: './store-autocomplete.html',
  styleUrls: ['./store-autocomplete.scss'],
  standalone: false,
})
export class storeAutoCompleteComponent implements OnInit, OnChanges, OnDestroy {
  /** The code of the store that is shown now. */
  @Input() store: string;
  @Output() onStore = new EventEmitter<string>();

  /** What the field shows: the current store. */
  shown = '';
  /** Stores on offer, as "name (code)" because two stores may share a name. */
  found: { code: string; label: string }[] = [];
  // the store switcher (and its all-stores API call) is for superadmins only
  isSuperadmin = false;
  readonly listId = `ly-stores-${nextId++}`;

  private typed = new Subject<string>();
  private subs = new Subscription();

  constructor(private storeService: StoreService, private storageService: StorageService) { }

  ngOnInit() {
    this.isSuperadmin = !!this.storageService.getUserRoles()?.isSuperadmin;
    this.subs.add(this.typed.pipe(debounceTime(250), switchMap(text => this.find(text)))
      .subscribe(stores => this.found = stores));
    this.showStore();
  }

  ngOnChanges() {
    this.showStore();
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  /** Entering the field offers the first stores and marks the name, so that typing replaces it. */
  enter(field: HTMLInputElement) {
    field.select();
    this.search('');
  }

  /** Runs on every change of the field; choosing from the list also arrives here, with the whole label. */
  type(text: string) {
    const store = this.found.find(one => one.label === text);
    if (store) {
      this.choose(store);
    } else {
      this.search(text);
    }
  }

  /** Leaving without a choice shows the current store again. */
  leave(field: HTMLInputElement) {
    field.value = this.shown;
  }

  private choose({ code, label }: { code: string; label: string }) {
    this.shown = label;
    if (code !== this.store) {
      this.store = code;
      this.onStore.emit(code);
    }
  }

  private search(text: string) {
    if (this.isSuperadmin) {
      this.typed.next(text.trim());
    }
  }

  private showStore() {
    if (!this.isSuperadmin || !this.store || this.shown.endsWith(`(${this.store})`)) {
      return;
    }
    const code = this.store;
    this.shown = code;
    this.subs.add(this.storeService.getStore(code).subscribe({
      next: store => {
        if (code === this.store) {
          this.shown = this.label(store);
        }
      },
      // the code stays in the field
      error: () => { },
    }));
  }

  private label({ name, code }: { name?: string; code: string }): string {
    return `${name || code} (${code})`;
  }

  /** The API tells capital letters apart, so "leaf" is also tried as "Leaf". */
  private find(text: string): Observable<{ code: string; label: string }[]> {
    const capital = text.replace(/(^|\s)\S/g, letter => letter.toUpperCase());
    return this.ask(text).pipe(
      switchMap(stores => stores.length || capital === text ? of(stores) : this.ask(capital)));
  }

  private ask(name: string): Observable<{ code: string; label: string }[]> {
    return this.storeService.getListOfStores({ page: 0, count: 20, ...(name ? { name } : {}) }).pipe(
      map(res => asList<any>(res?.data).map(store => ({ code: store.code, label: this.label(store) }))),
      catchError(() => of([])));
  }
}
