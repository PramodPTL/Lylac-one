import { Injectable } from '@angular/core';

import { Observable } from 'rxjs';
import { CrudService } from '../../shared/services/crud.service';

/** `store` is only needed for another store than the signed-in one (platform admin). */
@Injectable({
  providedIn: 'root',
})
export class OrdersService {

  constructor(
    private crudService: CrudService,
  ) {
  }

  getOrders(params): Observable<any> {
    return this.crudService.get('/v1/private/orders', params);
  }
  /** Number of orders per status, of products (total, listed, out of stock) and of customers. */
  getStatistics(store: string): Observable<any> {
    return this.crudService.get(`/v1/private/store/${store}/statistics`);
  }
  getOrderDetails(orderID, store?: string): Observable<any> {
    return this.crudService.get('/v1/private/orders/' + orderID, this.params(store));
  }
  getCountry(): Observable<any> {
    return this.crudService.get('/v1/country');
  }
  getZones(country: string): Observable<any> {
    return this.crudService.get('/v1/zones?code=' + country);
  }
  getHistory(orderID, store?: string): Observable<any> {
    return this.crudService.get('/v1/private/orders/' + orderID + '/history', this.params(store));
  }
  addHistory(orderID, param, store?: string): Observable<any> {
    return this.crudService.post('/v1/private/orders/' + orderID + '/history', param, { params: this.params(store) });
  }
  updateOrder(orderID, param, store?: string): Observable<any> {
    return this.crudService.patch('/v1/private/orders/' + orderID + '/customer', param, { params: this.params(store) });
  }
  getTransactions(orderID, store?: string): Observable<any> {
    return this.crudService.get('/v1/private/orders/' + orderID + '/payment/transactions', this.params(store));
  }

  private params(store?: string) {
    return store ? { store } : {};
  }
}
