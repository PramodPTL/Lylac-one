import { Component, EventEmitter, OnDestroy, OnInit, Output } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';
import { of, Subject, Subscription } from 'rxjs';
import { catchError, debounceTime, startWith, switchMap } from 'rxjs/operators';

import { asList } from '../../../shared/utils/as-list';
import { ErpService } from '../../services/erp.service';
import { Medicine, priceUnitOf, unitsText } from '../../shared/medicine';

interface Choice {
  medicine: Medicine;
  price: number;
}

/** The most medicines the API adds at once. */
const LIMIT = 100;

/**
 * Adds products straight from Lylac-One's medicine list (docs/v2/medicine-list-plan.md, phase 3): search, tick
 * medicines, type a price for each, add. What is ticked stays ticked through later searches.
 */
@Component({
  selector: 'ngx-erp-add-from-list',
  templateUrl: './erp-add-from-list.component.html',
  styleUrls: ['./erp-add-from-list.component.scss'],
  standalone: false,
})
export class ErpAddFromListComponent implements OnInit, OnDestroy {
  @Output() added = new EventEmitter<any[]>();
  @Output() cancelled = new EventEmitter<void>();

  readonly priceUnit = priceUnitOf;
  readonly limit = LIMIT;
  query = '';
  found: Medicine[] = [];
  searching = true;
  searchFailed = false;
  saving = false;
  failure = '';
  chosen: Choice[] = [];

  private readonly typed = new Subject<string>();
  private search: Subscription;

  constructor(private erp: ErpService, private translate: TranslateService) { }

  /** Every ticked medicine has a price of more than 0, in rupees and paise. */
  get ready(): boolean {
    return this.chosen.length > 0 && this.chosen.length <= LIMIT
      && this.chosen.every(c => c.price > 0 && Math.abs(c.price * 100 - Math.round(c.price * 100)) < 1e-6);
  }

  ngOnInit() {
    this.search = this.typed.pipe(debounceTime(300), startWith(''), switchMap(q => {
      this.searching = true;
      this.searchFailed = false;
      return this.erp.getQuietly('/catalog/global', { q: q.trim() }).pipe(catchError(() => {
        this.searchFailed = true;
        return of([]);
      }));
    })).subscribe(list => {
      this.searching = false;
      this.found = asList<Medicine>(list);
    });
  }

  ngOnDestroy() {
    this.search?.unsubscribe();
  }

  /** Strength, maker and units in one line, as far as they are known. */
  details(m: Medicine): string {
    return [m.strength, m.manufacturer, unitsText(m)].filter(Boolean).join(' · ');
  }

  look() {
    this.typed.next(this.query);
  }

  /** A medicine can be ticked when the list knows enough about it and the branch does not have it yet. */
  can(m: Medicine): boolean {
    return m.complete && !m.productId;
  }

  choiceOf(m: Medicine): Choice {
    return this.chosen.find(c => c.medicine.id === m.id);
  }

  tick(m: Medicine, on: boolean) {
    this.failure = '';
    this.chosen = this.chosen.filter(c => c.medicine.id !== m.id);
    if (on) {
      this.chosen = [...this.chosen, { medicine: m, price: null }];
    }
  }

  add() {
    if (!this.ready || this.saving) {
      return;
    }
    this.saving = true;
    this.failure = '';
    const medicines = this.chosen.map(c => ({ globalProductId: c.medicine.id, shopPrice: +c.price }));
    this.erp.postQuietly('/catalog/products/from-list', { medicines }).subscribe(products => {
      this.saving = false;
      this.added.emit(asList(products));
    }, e => {
      this.saving = false;
      this.failure = e?.error?.message || this.translate.instant('ERP.FAILED');
    });
  }
}
