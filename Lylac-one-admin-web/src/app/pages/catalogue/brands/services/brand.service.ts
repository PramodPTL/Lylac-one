import { Injectable } from '@angular/core';

import { CrudService } from '../../../shared/services/crud.service';
import { Observable } from 'rxjs';

@Injectable({
  providedIn: 'root',
})
export class BrandService {

  constructor(
    private crudService: CrudService,
  ) {
  }

  getListOfBrands(params: { lang: string; store: string | null; count: number; page: number; name?: string }):
    Observable<any> {
    return this.crudService.get(`/v1/private/manufacturers/`, params);
  }

  updateBrand(id: any, brand: any): Observable<any> {
    return this.crudService.put(`/v1/private/manufacturer/${id}`, brand);
  }

  getBrandById(id: string | null): Observable<any> {
    const params = {
      lang: '_all',
    };
    return this.crudService.get(`/v1/manufacturer/${id}`, params);
  }

  createBrand(brand: any, store?: string): Observable<any> {
    return this.crudService.post(`/v1/private/manufacturer`, brand, store ? { params: { store } } : undefined);
  }

  deleteBrand(id: any): Observable<any> {
    return this.crudService.delete(`/v1/private/manufacturer/${id}`);
  }

  checkCategoryCode(code: any): Observable<any> {
    const params = {
      code,
    };
    return this.crudService.get(`/v1/private/manufacturer/unique`, params);
  }

}
