import { Injectable } from '@angular/core';

import { CrudService } from './crud.service';
import { StorageService } from './storage.service';
import { Observable } from 'rxjs';

@Injectable({
  providedIn: 'root',
})
export class ManufactureService {

  constructor(
    private crudService: CrudService,
    private storageService: StorageService,
  ) {
  }

  /** Manufacturers belong to a store: without ?store= the backend returns the DEFAULT store's. */
  getManufacturers(): Observable<any> {
    return this.crudService.get(`/v1/manufacturers/`, { store: this.storageService.getMerchant() });
  }
}
