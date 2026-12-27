import { Component, EventEmitter, Input, OnDestroy, OnInit, Output } from '@angular/core';
import { Subject, Subscription } from 'rxjs';
import { debounceTime, distinctUntilChanged } from 'rxjs/operators';

export interface FilterSelect {
  key: string;
  /** Already translated: the name of the filter and of its "no filter" choice. */
  label: string;
  all: string;
  options: { value: string; label: string }[];
}

/** A date filter: one day box, its value `yyyy-MM-dd` under `key` (ADR 0050). */
export interface FilterDate {
  key: string;
  /** Already translated. */
  label: string;
}

/** Search box, select and date filters above a list. The parent keeps the values and asks the server. */
@Component({
  selector: 'ngx-filter-bar',
  templateUrl: './filter-bar.component.html',
  styleUrls: ['./filter-bar.component.scss'],
  standalone: false,
})
export class FilterBarComponent implements OnInit, OnDestroy {
  /** Already translated; without it there is no search box. */
  @Input() searchLabel: string;
  @Input() search = '';
  @Input() selects: FilterSelect[] = [];
  @Input() dates: FilterDate[] = [];
  /** The chosen value per select key. */
  @Input() values: Record<string, string> = {};

  @Output() searchChange = new EventEmitter<string>();
  @Output() valuesChange = new EventEmitter<Record<string, string>>();
  @Output() cleared = new EventEmitter<void>();

  private readonly typed = new Subject<string>();
  private sub: Subscription;

  get active(): boolean {
    return !!this.search || Object.values(this.values).some(v => !!v);
  }

  ngOnInit() {
    this.sub = this.typed.pipe(debounceTime(350), distinctUntilChanged())
      .subscribe(text => this.searchChange.emit(text));
  }

  ngOnDestroy() {
    this.sub.unsubscribe();
  }

  type(text: string) {
    this.search = text;
    this.typed.next(text.trim());
  }

  choose(key: string, value: string) {
    this.values = { ...this.values, [key]: value };
    this.valuesChange.emit(this.values);
  }

  clear() {
    this.search = '';
    this.values = {};
    // so that typing the same text again counts as a change; the parent reloads once, on `cleared`
    this.sub.unsubscribe();
    this.ngOnInit();
    this.cleared.emit();
  }
}
