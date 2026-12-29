import { Injectable } from '@angular/core';
import { HttpClient, HttpContext } from '@angular/common/http';
import { BehaviorSubject, Observable } from 'rxjs';
import { map, tap } from 'rxjs/operators';

import { CrudService } from '../../shared/services/crud.service';
import { SHOWS_OWN_ERROR } from '../../shared/interceptors/globalError.interceptor';
import { ERP_BRANCH_KEY } from '../../shared/interceptors/erp-branch.interceptor';
import { asList } from '../../shared/utils/as-list';
import { totalFrom } from '../../shared/utils/list-query';
import { ListPage } from '../../shared/utils/paged-list';

export interface ErpBranch {
  id: number;
  code: string;
  name: string;
  head: boolean;
  active: boolean;
  stateCode: string;
  reservationTimeoutHours: number;
}

export interface ErpContext {
  businessId: number;
  businessName: string;
  activated: boolean;
  owner: boolean;
  branchId: number;
  branchCode: string;
  branches: ErpBranch[];
  permissions: string[];
  features: string[];
  erpInventoryActive: boolean;
}

/** Calls the v2 ERP API (/v1/private/erp/...). The branch header is added by ErpBranchInterceptor. */
@Injectable({ providedIn: 'root' })
export class ErpService {
  readonly base = '/v1/private/erp';
  readonly context$ = new BehaviorSubject<ErpContext>(null);

  constructor(private crud: CrudService, private http: HttpClient) { }

  loadContext(): Observable<ErpContext> {
    return this.crud.get(`${this.base}/context`).pipe(tap((c: ErpContext) => this.context$.next(c)));
  }

  activate(): Observable<any> {
    return this.crud.post(`${this.base}/activation`, {});
  }

  selectBranch(branchId: number) {
    localStorage.setItem(ERP_BRANCH_KEY, String(branchId));
  }

  can(permission: string): boolean {
    const c = this.context$.value;
    return !!c && (c.owner || asList(c.permissions).includes(permission));
  }

  hasFeature(feature: string): boolean {
    const c = this.context$.value;
    return !!c && asList(c.features).includes(feature);
  }

  get(path: string, params?: any): Observable<any> {
    return this.crud.get(`${this.base}${path}`, params);
  }

  /**
   * One page of an ERP list: the rows, and the number of rows on all pages from the
   * `X-Total-Count` header (ADR 0050). Its failure is shown in the list's place.
   */
  getPage<T = any>(path: string, params?: Record<string, string>): Observable<ListPage<T>> {
    return this.http.get<T[]>(`${this.crud.url}${this.base}${path}`,
      { params, observe: 'response', context: new HttpContext().set(SHOWS_OWN_ERROR, true) })
      .pipe(map(response => ({
        items: asList<T>(response.body),
        total: totalFrom(response.headers.get('X-Total-Count')),
      })));
  }

  /** A read whose failure the screen shows itself, in its place: no message pops up. */
  getQuietly(path: string, params?: any): Observable<any> {
    return this.http.get(`${this.crud.url}${this.base}${path}`,
      { params, context: new HttpContext().set(SHOWS_OWN_ERROR, true) });
  }

  post(path: string, body: any): Observable<any> {
    return this.crud.post(`${this.base}${path}`, body);
  }

  /** A write whose failure the screen shows itself: no second message pops up. */
  postQuietly(path: string, body: any): Observable<any> {
    return this.http.post(`${this.crud.url}${this.base}${path}`, body,
      { context: new HttpContext().set(SHOWS_OWN_ERROR, true) });
  }

  put(path: string, body: any): Observable<any> {
    return this.crud.put(`${this.base}${path}`, body);
  }

  /** As `postQuietly`, for a change. */
  putQuietly(path: string, body: any): Observable<any> {
    return this.http.put(`${this.crud.url}${this.base}${path}`, body,
      { context: new HttpContext().set(SHOWS_OWN_ERROR, true) });
  }

  /** A file from the ERP API, such as an invoice PDF. */
  blob(path: string, params?: any): Observable<Blob> {
    return this.http.get(`${this.crud.url}${this.base}${path}`, { responseType: 'blob', params });
  }

  /** A file made by a POST, such as a document reprint. */
  postBlob(path: string, body: any, params?: any): Observable<Blob> {
    return this.http.post(`${this.crud.url}${this.base}${path}`, body, { responseType: 'blob', params });
  }

  /** Opens a file in a new tab (PDF) or downloads it under a name. */
  open(b: Blob, fileName?: string) {
    const url = URL.createObjectURL(b);
    if (fileName) {
      const a = document.createElement('a');
      a.href = url;
      a.download = fileName;
      a.click();
    } else {
      window.open(url, '_blank');
    }
    setTimeout(() => URL.revokeObjectURL(url), 60000);
  }

  delete(path: string): Observable<any> {
    return this.crud.delete(`${this.base}${path}`);
  }
}
