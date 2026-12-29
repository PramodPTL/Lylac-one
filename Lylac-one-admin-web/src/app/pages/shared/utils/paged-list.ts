import { Observable, Subscription } from 'rxjs';

import { asList } from './as-list';
import { ListQuery, listParams, PAGE_SIZES, SortDirection } from './list-query';

/** One page of a list from the API, with the number of rows on all pages when the API gives it. */
export interface ListPage<T> {
  items: T[];
  total: number | null;
}

export interface PagedListOptions {
  size?: number;
  /** The page sizes to choose from, when not the usual ones. */
  sizes?: number[];
  sort?: string | null;
  direction?: SortDirection | null;
  /** Filters the list starts with (for example a default status). */
  filters?: Record<string, string>;
  /**
   * Keeps page, size, sort and filters in the browser tab's session under this key, so that coming
   * back to the screen shows the list where it was left. Never use it for customer data.
   */
  storageKey?: string;
}

/**
 * A list paged, sorted and filtered by the API (ADR 0050), for screens that keep their lists in
 * tabs rather than in the address (the ERP). It asks for one page at a time, drops an answer that a
 * newer request has overtaken, goes back to page 1 when a filter, the sort or the size changes, and
 * to the last page when a filter leaves fewer pages than the one shown.
 */
export class PagedList<T = any> {
  rows: T[] = [];
  total: number | null = null;
  loading = false;
  failed = false;
  query: ListQuery;
  filters: Record<string, string>;
  readonly sizes: number[];

  private request: Subscription | null = null;
  private chosenFor: Record<string, string> | null = null;
  private chosenCache: Record<string, string> = {};

  constructor(private readonly fetch: (params: Record<string, string>) => Observable<ListPage<T>>,
              private readonly options: PagedListOptions = {}) {
    this.sizes = options.sizes ?? PAGE_SIZES;
    const saved = this.restore();
    this.query = saved?.query ?? {
      page: 1, size: options.size ?? 20, sort: options.sort ?? null, direction: options.direction ?? null,
    };
    this.filters = saved?.filters ?? { ...(options.filters || {}) };
  }

  /** True when a filter has a value other than the one the list starts with. */
  get filtered(): boolean {
    const start = this.options.filters || {};
    return Object.entries(this.filters).some(([key, value]) => !!value && value !== start[key]);
  }

  /**
   * The filters the person chose (not those the list starts with), for a filter bar. The same object
   * comes back until the filters change, so a template can bind it.
   */
  get chosen(): Record<string, string> {
    if (this.chosenFor !== this.filters) {
      const start = this.options.filters || {};
      this.chosenFor = this.filters;
      this.chosenCache = Object.fromEntries(Object.entries(this.filters)
        .filter(([key, value]) => !!value && value !== start[key]));
    }
    return this.chosenCache;
  }

  /** The API parameters: the filters that have a value, the page (from 0), the count and the sort. */
  params(): Record<string, string> {
    const params: Record<string, string> = {};
    Object.entries(this.filters).forEach(([key, value]) => {
      if (value !== '' && value != null) {
        params[key] = String(value);
      }
    });
    return { ...params, ...listParams(this.query) };
  }

  load(): void {
    this.request?.unsubscribe();
    this.loading = true;
    this.failed = false;
    this.save();
    this.request = this.fetch(this.params()).subscribe({
      next: page => {
        const rows = asList<T>(page?.items);
        const total = page?.total ?? null;
        // a filter left fewer pages than the one shown: show the last one instead
        if (!rows.length && total && this.query.page > 1) {
          this.outOfRange(Math.max(1, Math.ceil(total / this.query.size)));
          return;
        }
        this.rows = rows;
        this.total = total;
        this.loading = false;
      },
      error: () => {
        this.rows = [];
        this.total = null;
        this.loading = false;
        this.failed = true;
      },
    });
  }

  /** Changes filters (an empty value removes one) and goes back to page 1. */
  setFilters(change: Record<string, string>): void {
    this.filters = { ...this.filters, ...change };
    this.query = { ...this.query, page: 1 };
    this.load();
  }

  /** Removes every filter except those the list started with. */
  clearFilters(): void {
    this.filters = { ...(this.options.filters || {}) };
    this.query = { ...this.query, page: 1 };
    this.load();
  }

  setPage(page: number): void {
    this.query = { ...this.query, page: Math.max(1, page) };
    this.load();
  }

  setSize(size: number): void {
    this.query = { ...this.query, size, page: 1 };
    this.load();
  }

  setSort(state: { sort: string | null; direction: SortDirection | null }): void {
    this.query = { ...this.query, sort: state.sort, direction: state.direction, page: 1 };
    this.load();
  }

  /** Stops a request still under way, when the screen closes. */
  close(): void {
    this.request?.unsubscribe();
  }

  /** The page asked for is past the end: shows the last page. */
  protected outOfRange(lastPage: number): void {
    this.query = { ...this.query, page: lastPage };
    this.load();
  }

  private save(): void {
    if (!this.options.storageKey || typeof sessionStorage === 'undefined') {
      return;
    }
    try {
      sessionStorage.setItem(this.options.storageKey, JSON.stringify({ query: this.query, filters: this.filters }));
    } catch {
      // the list works without it
    }
  }

  private restore(): { query: ListQuery; filters: Record<string, string> } | null {
    if (!this.options.storageKey || typeof sessionStorage === 'undefined') {
      return null;
    }
    try {
      const saved = JSON.parse(sessionStorage.getItem(this.options.storageKey) || 'null');
      if (saved?.query && typeof saved.query.page === 'number' && typeof saved.query.size === 'number') {
        return { query: saved.query, filters: saved.filters || {} };
      }
    } catch {
      // a damaged entry is ignored
    }
    return null;
  }
}
