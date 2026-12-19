import { Injectable } from '@angular/core';

import { CrudService } from '../../../shared/services/crud.service';
import { Observable } from 'rxjs';
import { StorageService } from '../../../shared/services/storage.service';

@Injectable({
  providedIn: 'root',
})
export class TypesService {
  constructor(
    private crudService: CrudService,
    private storageService: StorageService,
  ) {}

  getListOfTypes(params: {
    store?: string | null;
    lang?: string;
    count?: number;
    page?: number;
  }): Observable<any> {
    return this.crudService.get(`/v1/private/product/types`, params);
  }

  getType(
    id: string,
    params: { lang: string; store: string | null },
  ): Observable<any> {
    return this.crudService.get(`/v1/private/product/type/${id}`, params);
  }

  createType(req: any): Observable<any> {
    const reqparams = {
      store: this.storageService.getMerchant(),
      lang: this.storageService.getLanguage(),
    };
    return this.crudService.post('/v1/private/product/type', req, { params: reqparams });
  }

  updateType(id: string, req: any): Observable<any> {
    const reqparams = {
      store: this.storageService.getMerchant(),
      lang: this.storageService.getLanguage(),
    };
    return this.crudService.put(
      `/v1/private/product/type/${id}`,
      req,
      { params: reqparams },
    );
  }

  deleteType(id: any): Observable<any> {
    const reqparams = {
      store: this.storageService.getMerchant(),
      lang: this.storageService.getLanguage(),
    };
    return this.crudService.delete(`/v1/private/product/type/${id}`, { params: reqparams });
  }

  checkCode(code: string): Observable<any> {
    const reqparams = {
      store: this.storageService.getMerchant(),
      lang: this.storageService.getLanguage(),
    };
    return this.crudService.get(
      '/v1/private/product/type/unique?code=' + code,
      reqparams,
    );
  }
}
