import { Injectable } from '@angular/core';
import { HttpHeaders } from '@angular/common/http';

import { CrudService } from '../../shared/services/crud.service';
import { Observable } from 'rxjs';
import { StorageService } from '../../shared/services/storage.service';
import { BehaviorSubject } from 'rxjs';
import { Store } from '../models/store';

@Injectable({
  providedIn: 'root',
})
export class StoreService {


  constructor(
    private crudService: CrudService,
    private storageService: StorageService,
  ) {
  }


  getStore(code): Observable<any> {
    return this.crudService.get(`/v1/private/store/${code}`);
  }

  getListOfStores(params): Observable<any> {
    return this.crudService.get(`/v1/private/stores`, params);
  }

  getListOfMerchantStoreNames(params): Observable<any> {
    return this.crudService.get(`/v1/private/stores/names`, params);
  }

  checkIfStoreExist(code): Observable<any> {
    const params = {
      'code': code,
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

  // PAGE CONTENT

  getPageContent(pageCode: string, storeCode: string): Observable<any> {
    const params = {
      lang: '_all',
      store: storeCode,
    };
    return this.crudService.getWithEmpty(`/v1/private/content/any/${pageCode}`, params);
  }

  updatePageContent(id, content: any): Observable<any> {
    return this.crudService.put(`/v1/private/content/page/${id}`, content);
  }

  createPageContent(content: any, storeCode: string): Observable<any> {

    return this.crudService.postWithStoreParam(`/v1/private/content/page`, content, storeCode);
  }

  // end PAGE CONTENT

  // start BRANDING

  getBrandingDetails(code): Observable<any> {
    return this.crudService.get(`/v1/private/store/${code}/marketing`);
  }

  updateSocialNetworks(body: any): Observable<any> {
    const code = this.storageService.getMerchant();
    return this.crudService.post(`/v1/private/store/${code}/marketing`, body);
  }

  addStoreLogo(file: any): Observable<any> {
    const code = this.storageService.getMerchant();
    const uploadData = new FormData();
    uploadData.append('file', file, file.name);
    return this.crudService.post(`/v1/private/store/${code}/marketing/logo`, uploadData);
  }

  removeStoreLogo(code: string): Observable<any> {
    return this.crudService.delete(`/v1/private/store/${code}/marketing/logo`);
  }

  // end BRANDING

  // start DELIVERY SETTINGS

  getDeliverySettings(code: string): Observable<any> {
    return this.crudService.get(`/v1/private/store/${code}/delivery`);
  }

  updateDeliverySettings(code: string, body: any): Observable<any> {
    return this.crudService.put(`/v1/private/store/${code}/delivery`, body);
  }

  // end DELIVERY SETTINGS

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
