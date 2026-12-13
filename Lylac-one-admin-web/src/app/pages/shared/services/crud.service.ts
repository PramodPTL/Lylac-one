import { Injectable } from '@angular/core';

import { Observable, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { environment } from '../../../../environments/environment';
import { HttpClient } from '@angular/common/http';
import { Country } from '../models/country';

@Injectable({
  providedIn: 'root',
})
export class CrudService {
  url = environment.apiUrl;
  shippingUrl = environment.shippingApi;

  constructor(private http: HttpClient) { }

  getShipping(path: string, params?: { [param: string]: string | string[]; }): Observable<any> {
    return this.http.get(`${this.shippingUrl}${path}`, { responseType: 'json', params });
  }
  postShipping(path: string, body: any | null, options?: any): Observable<any> {
    return this.http.post(`${this.shippingUrl}${path}`, body, options);
  }
  deleteShipping(path: string, options?: any): Observable<any> {
    return this.http.delete(`${this.shippingUrl}${path}`, options);
  }
  putShipping(path: string, body: any | null, options?: any): Observable<any> {
    return this.http.put(`${this.shippingUrl}${path}`, body, options);
  }
  get(path: string, params?: any): Observable<any> {
    return this.http.get(`${this.url}${path}`, { responseType: 'json', params });
  }

  getBaseUrl() {
    return `${this.url}`;
  }

  getWithEmpty(path: string, params?: { [param: string]: string | string[]; }): Observable<any> {
    return this.http.get(`${this.url}${path}`, { responseType: 'json', params }).pipe(catchError(error => of(error)));
  }

  post(path: string, body: any | null, options?: any): Observable<any> {
    return this.http.post(`${this.url}${path}`, body, options);
  }

  postWithStoreParam(path: string, body: any | null, storeCode: string, options?: any): Observable<any> {
    if (storeCode) {
      path = path + '?store=' + storeCode;
    }
    return this.http.post(`${this.url}${path}`, body, options);
  }

  patch(path: string, body: any | null, options?: any) {
    return this.http.patch(`${this.url}${path}`, body, options);
  }

  put(path: string, body: any | null, options?: any): Observable<any> {
    return this.http.put(`${this.url}${path}`, body, options);
  }

  delete(path: string, options?: any): Observable<any> {
    return this.http.delete(`${this.url}${path}`, options);
  }

  listCountriesByLanguage(lang: string): Observable<Country[]> {
    let countryUrl = this.url + `/v1/country?lang=` + lang;

    return this.http.get<Country[]>(countryUrl);
    //.publishReplay(1) // this tells Rx to cache the latest emitted value
    //.refCount(); // and this tells Rx to keep the Observable alive as long as there are any Subscribers
    //;

  }


}
