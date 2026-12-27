import { Injectable } from '@angular/core';

import { CrudService } from '../../../shared/services/crud.service';
import { StorageService } from '../../../shared/services/storage.service';
import { Observable } from 'rxjs';
import { switchMap } from 'rxjs/operators';

export interface CategoryChange {
  parent?: { id: number; code: string } | null;
  sortOrder?: number;
  visible?: boolean;
  descriptions?: any[];
}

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

  /** The category with its texts in every language. `store` only when it is not the signed-in one. */
  getCategoryById(id: any, store?: string): Observable<any> {
    return this.crudService.get(`/v1/category/id/${id}`, { lang: '_all', ...this.of(store) });
  }

  getCategoryByProductId(id: any): Observable<any> {
    const params = {
      store: this.storageService.getMerchant(),
      lang: this.storageService.getLanguage(),
    };
    return this.crudService.get(`/v1/category/product/${id}`, params);
  }

  addCategory(category: any, store?: string): Observable<any> {
    return this.crudService.post(`/v1/private/category`, category, { params: this.of(store) });
  }

  /**
   * Changes some values and keeps the rest: the API writes every value it gets, so the category is read first.
   * Saving also works out the place in the tree again. PUT …/move is not used, because it leaves the
   * subcategories of a moved category with their old place.
   */
  changeCategory(id: any, change: CategoryChange, store?: string): Observable<any> {
    return this.getCategoryById(id, store).pipe(switchMap(now => this.crudService.put(`/v1/private/category/${id}`, {
      id,
      code: now.code,
      sortOrder: now.sortOrder,
      visible: now.visible,
      featured: now.featured,
      parent: now.parent ? { id: now.parent.id, code: now.parent.code } : null,
      descriptions: now.descriptions,
      ...change,
    }, { params: this.of(store) })));
  }

  updateCategoryVisibility(category: { id: any; code: string; visible: boolean }, store?: string): Observable<any> {
    return this.crudService.patch(`/v1/private/category/${category.id}/visible`, category, { params: this.of(store) });
  }

  /** The API also deletes the subcategories and every product in them: ask for the products first. */
  deleteCategory(id: any, store?: string): Observable<any> {
    return this.crudService.delete(`/v1/private/category/${id}`, { params: this.of(store) });
  }

  checkCategoryCode(code: any, store?: string): Observable<any> {
    return this.crudService.get(`/v1/private/category/unique`, { code, ...this.of(store) });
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

  private of(store?: string): { store?: string } {
    return store ? { store } : {};
  }
}
