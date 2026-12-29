import { ActivatedRoute, ParamMap, Router } from '@angular/router';
import { Observable } from 'rxjs';

import { listChange, readListQuery, SortDirection } from './list-query';
import { ListPage, PagedList } from './paged-list';

/** Page sizes of the lists that keep their place in the address (ADR 0051). */
export const ADDRESS_PAGE_SIZES = [25, 50, 100];

export interface AddressListOptions {
  /** The order the list starts in. */
  sort: string;
  direction: SortDirection;
  /** The sort keys the API knows; another one in the address is ignored. */
  sorts: string[];
  /** The API parameters of the filters, under the same names in the address. */
  filters: string[];
}

/**
 * A paged list whose page, size, sort and filters are kept in the address (ADR 0051), so a refresh, Back
 * and a shared link show the same rows. The screen calls `read` with the address, at the start and whenever
 * it changes; every choice only changes the address.
 */
export class AddressList<T = any> extends PagedList<T> {
  constructor(fetch: (params: Record<string, string>) => Observable<ListPage<T>>, private readonly router: Router,
              private readonly route: ActivatedRoute, private readonly place: AddressListOptions) {
    super(fetch, {
      size: ADDRESS_PAGE_SIZES[0], sizes: ADDRESS_PAGE_SIZES, sort: place.sort, direction: place.direction,
    });
  }

  read(address: ParamMap): void {
    const query = readListQuery(address, { size: ADDRESS_PAGE_SIZES[0], sizes: this.sizes, sorts: this.place.sorts });
    this.query = query.sort ? { ...query, direction: query.direction ?? 'asc' }
      : { ...query, sort: this.place.sort, direction: this.place.direction };
    this.filters = Object.fromEntries(this.place.filters.map(key => [key, address.get(key) ?? '']));
    this.load();
  }

  override setFilters(change: Record<string, string>): void {
    this.go(change);
  }

  override clearFilters(): void {
    this.go(Object.fromEntries(this.place.filters.map(key => [key, null])));
  }

  override setPage(page: number): void {
    this.go({ page: page > 1 ? page : null });
  }

  override setSize(size: number): void {
    this.go({ size });
  }

  override setSort(state: { sort: string | null; direction: SortDirection | null }): void {
    this.go({ sort: state.sort, dir: state.sort ? state.direction : null });
  }

  protected override outOfRange(lastPage: number): void {
    this.go({ page: lastPage }, true);
  }

  private go(change: Record<string, any>, replaceUrl = false): void {
    this.router.navigate([], {
      relativeTo: this.route, queryParams: listChange(change), queryParamsHandling: 'merge', replaceUrl,
    });
  }
}
