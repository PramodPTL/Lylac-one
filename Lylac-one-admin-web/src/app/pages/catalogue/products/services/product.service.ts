import { Injectable } from '@angular/core';

import { CrudService } from '../../../shared/services/crud.service';
import { Observable } from 'rxjs';
import { map, switchMap } from 'rxjs/operators';
import { StorageService } from '../../../shared/services/storage.service';
import { UrlTree, UrlSegment, UrlSegmentGroup, Router, PRIMARY_OUTLET } from '@angular/router';
import { Location } from '@angular/common';

@Injectable({
  providedIn: 'root',
})
export class ProductService {
  constructor(
    private crudService: CrudService,
    private storageService: StorageService,
  ) {}

  getListOfProducts(
    params: { [more: string]: any; store: string | null; lang: string; count: number; page?: number },
  ): Observable<any> {
    //release 3.2.1 use V2
    return this.crudService.get(`/v2/products`, params);
  }

  /** Every price of the product, with the stored amounts and sale dates. */
  getPrices(sku: string, store?: string): Observable<any> {
    return this.crudService.get(`/v1/private/product/${encodeURIComponent(sku)}/prices`, this.storeParams({}, store));
  }

  updatePrice(sku: string, inventoryId: number, priceId: number, price: any, store?: string): Observable<any> {
    return this.crudService.put(
      `/v1/private/product/${encodeURIComponent(sku)}/inventory/${inventoryId}/price/${priceId}`,
      price,
      { params: this.storeParams({}, store) },
    );
  }

  /** The API always writes `available` and `quantity`; without a price it keeps the price. */
  updateProductFromTable(
    id: any, product: { available: any; price?: any; quantity: any }, store?: string,
  ): Observable<any> {
    return this.crudService.patch(`/v1/private/product/${id}`, product, { params: this.storeParams({}, store) });
  }

  /**
   * Changes one or more of these and gives what is stored now. The API always writes all but the price, so
   * the others are read right before: those in an open list may be older than the last order.
   */
  changeInList(
    id: any, change: { available?: boolean; quantity?: number; price?: number }, store?: string,
  ): Observable<{ available: boolean; quantity: number }> {
    return this.getProductDefinitionById(id, store).pipe(
      switchMap(product => {
        const now = { available: product.visible, quantity: product.inventory?.quantity ?? 0, ...change };
        return this.updateProductFromTable(id, now, store).pipe(map(() => now));
      }),
    );
  }

  updateProduct(id: any, product: any, store?: string): Observable<any> {
    return this.crudService.put(`/v2/private/product/${id}`, product, { params: this.storeParams({}, store) });
  }

  getProductById(id: string | null, store?: string): Observable<any> {
    const params = {
      lang: '_all',
      ...(store ? { store } : {}),
    };
    return this.crudService.get(`/v1/product/${id}`, params);
  }

  /** The product's pharmacy details (ADR 0021); saved is false when it has none yet. */
  getPharmacyDetails(id: any, store?: string): Observable<any> {
    return this.crudService.get(`/v1/private/product/${id}/pharmacy`, this.storeParams({}, store));
  }

  /** Replaces the product's pharmacy details; a field left out is cleared. */
  savePharmacyDetails(id: any, body: any, store?: string): Observable<any> {
    return this.crudService.put(`/v1/private/product/${id}/pharmacy`, body, { params: this.storeParams({}, store) });
  }

  /** The products linked to this one (storefront plan §8.8): RELATED_ITEM or BUNDLED_ITEM, hidden ones too. */
  getRelations(id: number, type: string, store?: string): Observable<any> {
    return this.crudService.get(`/v1/private/product/${id}/related`, this.storeParams({ type }, store));
  }

  /** Links another of the store's products; at most 10 of each kind. */
  addRelation(id: number, relatedId: number, type: string, store?: string): Observable<any> {
    return this.crudService.post(`/v1/private/product/${id}/related/${relatedId}`, null, {
      params: this.storeParams({ type }, store),
    });
  }

  removeRelation(id: number, relatedId: number, type: string, store?: string): Observable<any> {
    return this.crudService.delete(`/v1/private/product/${id}/related/${relatedId}`, {
      params: this.storeParams({ type }, store),
    });
  }

  /** The store's products whose name contains the text, hidden ones included for staff. */
  searchProducts(name: string, store?: string): Observable<any> {
    return this.crudService.get(`/v2/products`, this.storeParams({ name, lang: 'en', count: '10' }, store));
  }

  /** The drug schedule codes a product may carry (provisional list, ADR 0021). */
  getDrugSchedules(store?: string): Observable<string[]> {
    return this.crudService.get(`/v1/private/pharmacy/schedules`, this.storeParams({}, store));
  }

  getProductDefinitionById(id: any, store?: string): Observable<any> {
    const params = this.storeParams({ lang: '_all' }, store);
    return this.crudService.get(`/v2/private/product/${id}`, params);
  }

  getProductDefinitionBySku(sku: any): Observable<any> {
    const params = {
      lang: '_all',
    };
    return this.crudService.get(`/v2/product/${sku}`, params);
  }

  createProduct(product: any, store?: string): Observable<any> {
    return this.crudService.post(`/v2/private/product`, product, { params: this.storeParams({}, store) });
  }

  deleteProduct(id: any, store?: string): Observable<any> {
    return this.crudService.delete(`/v1/private/product/${id}`, { params: this.storeParams({}, store) });
  }

  getProductTypes(store?: string): Observable<any> {
    return this.crudService.get(`/v1/private/product/types`, this.storeParams({}, store));
  }

  checkProductSku(code: any, store?: string): Observable<any> {
    const params = this.storeParams({ code }, store);
    return this.crudService.get(`/v1/private/product/unique`, params);
  }

  addProductToCategory(productId: any, categoryId: any): Observable<any> {
    return this.crudService.post(
      `/v1/private/product/${productId}/category/${categoryId}`,
      {},
      { params: this.storeParams() },
    );
  }

  removeProductFromCategory(productId: any, categoryId: any, store?: string): Observable<any> {
    return this.crudService.delete(
      `/v1/private/product/${productId}/category/${categoryId}`,
      { params: this.storeParams({}, store) },
    );
  }
  getProductByOrder(): Observable<any> {
    return this.crudService.get(`/v1/products?count=200&lang=en&page=0`);
  }
  getProductOrderById(id: any): Observable<any> {
    return this.crudService.get(
      `/v1/products?category=${id}&count=200&lang=en&page=0`,
    );
  }
  getProductIdRoute(router: Router, location: Location) {
    const tree: UrlTree = router.parseUrl(location.path());
    const g: UrlSegmentGroup = tree.root.children[PRIMARY_OUTLET];
    const s: UrlSegment[] = g.segments; // returns 2 segments
    return s[4].path;
  }

  /** Admin (/private) calls must name the store, otherwise the backend resolves DEFAULT and refuses a store owner. */
  private storeParams(extra: { [param: string]: string } = {}, store?: string) {
    return { store: store || this.storageService.getMerchant(), ...extra };
  }
}
