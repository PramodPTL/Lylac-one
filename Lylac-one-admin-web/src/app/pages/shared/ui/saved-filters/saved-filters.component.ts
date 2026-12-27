import { Component, ElementRef, EventEmitter, Input, OnChanges, Output, ViewChild } from '@angular/core';

import { asList } from '../../utils/as-list';

export interface SavedFilter {
  name: string;
  values: Record<string, string>;
}

/**
 * Filters kept under a name in this browser. Not for lists that are searched by customer: names and
 * phone numbers must not stay behind on a shared computer.
 */
@Component({
  selector: 'ngx-saved-filters',
  templateUrl: './saved-filters.component.html',
  styleUrls: ['./saved-filters.component.scss'],
  standalone: false,
})
export class SavedFiltersComponent implements OnChanges {
  /** Names the list, and whatever its values belong to: the user and the store. */
  @Input() storageKey: string;
  /** The filters in use; empty values do not count. */
  @Input() current: Record<string, string> = {};
  @Output() applied = new EventEmitter<Record<string, string>>();

  saved: SavedFilter[] = [];
  naming = false;

  get inUse(): Record<string, string> {
    return Object.fromEntries(Object.entries(this.current).filter(([, value]) => !!value));
  }

  /** There is something to save that is not saved yet. */
  get canSave(): boolean {
    return Object.keys(this.inUse).length > 0 && !this.saved.some(filter => this.isCurrent(filter));
  }

  /** The name box appears on demand and is what the user wants next. */
  @ViewChild('name') set nameBox(box: ElementRef<HTMLInputElement>) {
    box?.nativeElement.focus();
  }

  ngOnChanges() {
    this.saved = this.read();
    this.naming = this.naming && this.canSave;
  }

  isCurrent(filter: SavedFilter): boolean {
    const keys = new Set([...Object.keys(filter.values), ...Object.keys(this.inUse)]);
    return [...keys].every(key => filter.values[key] === this.inUse[key]);
  }

  save(text: string) {
    const name = text.trim();
    if (name) {
      this.write([...this.saved.filter(filter => filter.name !== name), { name, values: this.inUse }]);
      this.naming = false;
    }
  }

  remove(filter: SavedFilter) {
    this.write(this.saved.filter(other => other !== filter));
  }

  private write(filters: SavedFilter[]) {
    this.saved = filters;
    localStorage.setItem(this.storageKey, JSON.stringify(filters));
  }

  private read(): SavedFilter[] {
    try {
      return asList<SavedFilter>(JSON.parse(localStorage.getItem(this.storageKey)));
    } catch {
      return [];
    }
  }
}
