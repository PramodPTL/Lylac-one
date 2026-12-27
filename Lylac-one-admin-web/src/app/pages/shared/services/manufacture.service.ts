import { Injectable } from '@angular/core';

import { CrudService } from './crud.service';
import { StorageService } from './storage.service';
import { forkJoin, Observable, of } from 'rxjs';
import { map, switchMap } from 'rxjs/operators';

/** The API returns at most this many records a page. */
const PAGE_SIZE = 200;

@Injectable({
  providedIn: 'root',
})
export class ManufactureService {

  constructor(
    private crudService: CrudService,
    private storageService: StorageService,
  ) {
  }

  /**
   * Every manufacturer of the store (the current one unless another is named), read page by page.
   * Manufacturers belong to a store: without ?store= the backend returns the DEFAULT store's.
   */
  getManufacturers(store?: string): Observable<any[]> {
    return this.getPage(0, store).pipe(
      switchMap(first => {
        const pages = first?.totalPages || 1;
        const rest = Array.from({ length: pages - 1 }, (_, index) => this.getPage(index + 1, store));
        return rest.length ? forkJoin(rest).pipe(map(others => [first, ...others])) : of([first]);
      }),
      map(pages => pages.reduce((all, page) => all.concat(page?.manufacturers || []), [])),
    );
  }

  private getPage(page: number, store?: string): Observable<any> {
    return this.crudService.get(`/v1/manufacturers/`, {
      store: store || this.storageService.getMerchant(), page, count: PAGE_SIZE,
    });
  }
}
