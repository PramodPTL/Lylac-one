import { Injectable } from '@angular/core';

import { CrudService } from '../../../shared/services/crud.service';
import { StorageService } from '../../../shared/services/storage.service';
import { Observable } from 'rxjs';

@Injectable({
  providedIn: 'root',
})
export class CategoryService {
  constructor(
    private crudService: CrudService,
    private storageService: StorageService,
  ) {}

  getListOfCategories(params: {
    lang: string | null;
    store?: string | null;
    count?: number;
    page: number;
  }): Observable<any> {
    return this.crudService.get(`/v1/category`, params);
  }

  getCategoryById(id: string | null): Observable<any> {
    const params = {
      lang: '_all',
    };
    return this.crudService.get(`/v1/category/id/${id}`, params);
  }

  getCategoryByProductId(id: any): Observable<any> {
    const params = {
      store: this.storageService.getMerchant(),
      lang: this.storageService.getLanguage(),
    };
    return this.crudService.get(`/v1/category/product/${id}`, params);
  }

  addCategory(category: any): Observable<any> {
    return this.crudService.post(`/v1/private/category`, category);
  }

  updateCategory(id: any, category: any): Observable<any> {
    return this.crudService.put(`/v1/private/category/${id}`, category);
  }

  updateCategoryVisibility(category: { id: any }): Observable<any> {
    return this.crudService.patch(
      `/v1/private/category/${category.id}/visible`,
      category,
    );
  }

  deleteCategory(id: any): Observable<any> {
    return this.crudService.delete(`/v1/private/category/${id}`);
  }

  checkCategoryCode(code: any): Observable<any> {
    const params = {
      code: code,
    };
    return this.crudService.get(`/v1/private/category/unique`, params);
  }

  updateHierarchy(childId: any, parentId: any): Observable<any> {
    return this.crudService.put(
      `/v1/private/category/${childId}/move/${parentId}`,
      {},
    );
  }

  filterCategory(data: {
    count: any;
    page: any;
    lang?: string | null;
    name?: any;
  }): Observable<any> {
    return this.crudService.get(
      `/v1/category?count=${data.count}&page=${data.page}&name=${data.name}`,
    );
  }
}
