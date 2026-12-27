import { Injectable } from '@angular/core';

import { Observable } from 'rxjs';
import { CrudService } from '../../shared/services/crud.service';

/** `store` is the store the customer used: the API finds an account only there (ADR 0017). */
@Injectable({
  providedIn: 'root',
})
export class CustomersService {

  constructor(
    private crudService: CrudService,
  ) {
  }
  /**
   * One page of the store's customers (ADR 0050): `page` counted from 0, `count` rows, an optional
   * `q` (name, e-mail or phone), `sort` (name, email, created) and `direction`. The answer carries
   * `recordsTotal` and `totalPages`.
   */
  getCustomers(params: Record<string, string>): Observable<any> {
    return this.crudService.get('/v1/private/customers', params);
  }
  getCustomerDetails(customerID: string, store?: string): Observable<any> {
    return this.crudService.get('/v1/private/customer/' + customerID, this.params(store));
  }
  deleteCustomer(customerID: string, store: string | null): Observable<any> {
    return this.crudService.delete('/v1/private/customer/' + customerID, { params: this.params(store) });
  }
  getCountry(): Observable<any> {
    return this.crudService.get('/v1/country');
  }
  getZones(country: string): Observable<any> {
    return this.crudService.get('/v1/zones?code=' + country);
  }
  addCustomers(param: any, store?: string): Observable<any> {
    return this.crudService.post('/v1/private/customer', param, { params: this.params(store) });
  }
  updateCustomers(param: any, customerID: string, store?: string): Observable<any> {
    return this.crudService.put('/v1/private/customer/' + customerID, param, { params: this.params(store) });
  }

  private params(store?: string) {
    return store ? { store } : {};
  }
}
