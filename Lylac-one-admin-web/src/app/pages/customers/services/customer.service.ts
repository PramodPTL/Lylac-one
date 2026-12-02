import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';

import { environment } from '../../../../environments/environment';
import { Observable } from 'rxjs';
import { CrudService } from '../../shared/services/crud.service';
import { StorageService } from '../../shared/services/storage.service';

@Injectable({
  providedIn: 'root'
})
export class CustomersService {

  constructor(
    private crudService: CrudService,
    private storageService: StorageService,
  ) {
  }
  getCustomers(params: { store: string | null; lang: string; count: number; page: number; }): Observable<any> {
    return this.crudService.get('/v1/private/customers', params);
  }
  getCustomerDetails(customerID: string): Observable<any> {
    return this.crudService.get('/v1/private/customer/' + customerID);
  }

  deleteCustomer(customerID: string, store: string | null): Observable<any> {
    const params = {
      store: store
    };
    return this.crudService.delete('/v1/private/customer/' + customerID, params);
  }

  getGroup(): Observable<any> {
    return this.crudService.get('/v1/sec/private/groups')
  }
  getCountry(): Observable<any> {
    return this.crudService.get('/v1/country')
  }
  getBillingZone(value: string): Observable<any> {
    return this.crudService.get('/v1/zones?code=' + value)
  }
  getShippingZone(value: string): Observable<any> {
    return this.crudService.get('/v1/zones?code=' + value)
  }
  addCustomers(param: { billing: { company: string; address: string; city: string; postalCode: string; stateProvince: string; country: string; zone: string; firstName: string; lastName: string; phone: string; }; delivery: { company: string; address: string; city: string; postalCode: string; stateProvince: string; country: string; zone: string; firstName: string; lastName: string; }; emailAddress: string; groups: any[]; language: string; userName: string; }): Observable<any> {
    return this.crudService.post('/v1/private/customer', param);
  }
  updateCustomers(param: { id: any; billing: { company: string; address: string; city: string; postalCode: string; country: string; zone: string; firstName: string; lastName: string; phone: string; }; delivery: { company: string; address: string; city: string; postalCode: string; country: string; zone: string; firstName: string; lastName: string; }; emailAddress: string; }, customerID: string): Observable<any> {
    return this.crudService.put('/v1/private/customer/' + customerID, param);
  }
  setPassword(obj: { username: string; password: any; }): Observable<any>  {
    const params = {
      store: this.storageService.getMerchant()
    };
    return this.crudService.put('/v1/private/customer/password', obj, { params });
  }            
}
