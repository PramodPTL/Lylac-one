import { Injectable } from '@angular/core';
import { HttpHeaders } from '@angular/common/http';

import { CrudService } from '../../shared/services/crud.service';
import { Observable } from 'rxjs';
import { switchMap } from 'rxjs/operators';

@Injectable({
  providedIn: 'root',
})
export class StoreService {


  constructor(
    private crudService: CrudService,
  ) {
  }


  getStore(code): Observable<any> {
    return this.crudService.get(`/v1/merchant/store/${code}`);
  }

  getListOfStores(params): Observable<any> {
    return this.crudService.get(`/v1/private/stores`, params);
  }

  getListOfMerchantStoreNames({ store, ...params }: any): Observable<any> {
    // an empty store reads as DEFAULT, which a pharmacy's admin may not use: the interceptor names their own
    return this.crudService.get(`/v1/private/stores/names`, store ? { ...params, store } : params);
  }

  checkIfStoreExist(code): Observable<any> {
    const params = {
      code,
    };
    return this.crudService.get(`/v1/private/store/unique`, params);
  }

  createStore(store: any): Observable<any> {
    return this.crudService.post(`/v1/private/store`, store);
  }

  deleteStore(storeCode: any): Observable<any> {
    return this.crudService.delete(`/v1/private/store/${ storeCode }`);
  }

  updateStore(store: any): Observable<any> {
    return this.crudService.put(`/v1/private/store/${ store.code }`, store);
  }

  /**
   * Changes a store's name and public texts. The API clears the currency, cache and format switches a
   * request leaves out, so this reads the store first and sends them back; address, languages and
   * units stay as they are when left out.
   */
  changeProfile(code: string, name: string, profile: Record<string, any>): Observable<any> {
    return this.getStore(code).pipe(switchMap(store => this.updateStore({
      code, name, profile,
      email: store.email ?? '',
      phone: store.phone ?? '',
      currency: store.currency,
      currencyFormatNational: store.currencyFormatNational,
      useCache: store.useCache,
      retailer: store.retailer,
    })));
  }

  // PAGE CONTENT

  getPageContent(pageCode: string, storeCode: string): Observable<any> {
    const params = {
      lang: '_all',
      store: storeCode,
    };
    return this.crudService.getWithEmpty(`/v1/private/content/any/${pageCode}`, params);
  }

  updatePageContent(id, content: any, storeCode: string): Observable<any> {
    return this.crudService.put(`/v1/private/content/page/${id}`, content, { params: { store: storeCode } });
  }

  createPageContent(content: any, storeCode: string): Observable<any> {

    return this.crudService.postWithStoreParam(`/v1/private/content/page`, content, storeCode);
  }

  // end PAGE CONTENT

  // start BRANDING

  getBrandingDetails(code): Observable<any> {
    return this.crudService.get(`/v1/private/store/${code}/marketing`);
  }

  updateSocialNetworks(code: string, body: any): Observable<any> {
    return this.crudService.post(`/v1/private/store/${code}/marketing`, body);
  }

  addStoreLogo(code: string, file: any): Observable<any> {
    const uploadData = new FormData();
    uploadData.append('file', file, file.name);
    return this.crudService.post(`/v1/private/store/${code}/marketing/logo`, uploadData);
  }

  removeStoreLogo(code: string): Observable<any> {
    return this.crudService.delete(`/v1/private/store/${code}/marketing/logo`);
  }

  // end BRANDING

  // start DELIVERY SETTINGS

  getStorefrontSettings(code: string): Observable<any> {
    return this.crudService.get(`/v1/private/store/${code}/storefront`);
  }

  updateStorefrontSettings(code: string, body: any): Observable<any> {
    return this.crudService.put(`/v1/private/store/${code}/storefront`, body);
  }

  getDeliverySettings(code: string): Observable<any> {
    return this.crudService.get(`/v1/private/store/${code}/delivery`);
  }

  updateDeliverySettings(code: string, body: any): Observable<any> {
    return this.crudService.put(`/v1/private/store/${code}/delivery`, body);
  }

  // end DELIVERY SETTINGS

  // start LISTING ON LYLAC-ONE'S OWN PAGES (brand site plan 6.1)

  getDirectoryListing(code: string): Observable<any> {
    return this.crudService.get(`/v1/private/store/${code}/directory`);
  }

  updateDirectoryListing(code: string, listed: boolean): Observable<any> {
    return this.crudService.put(`/v1/private/store/${code}/directory`, { listed });
  }

  // end LISTING

  // start STOCK IMPORT (ADR 0022)

  getStockSettings(code: string): Observable<any> {
    return this.crudService.get(`/v1/private/store/${code}/stock/settings`);
  }

  updateStockSettings(code: string, body: { lowStockThreshold: number | null }): Observable<any> {
    return this.crudService.put(`/v1/private/store/${code}/stock/settings`, body);
  }

  /** Sends the CSV as text; countedAt is an ISO time with offset, or blank for now. */
  importStockCsv(code: string, csv: string, countedAt: string | null): Observable<any> {
    const query = countedAt ? `?countedAt=${encodeURIComponent(countedAt)}` : '';
    return this.crudService.post(`/v1/private/store/${code}/stock/csv${query}`, csv,
      { headers: new HttpHeaders({ 'Content-Type': 'text/csv' }) });
  }

  newStockKey(code: string): Observable<any> {
    return this.crudService.post(`/v1/private/store/${code}/stock/key`, null);
  }

  removeStockKey(code: string): Observable<any> {
    return this.crudService.delete(`/v1/private/store/${code}/stock/key`);
  }

  // end STOCK IMPORT

}
