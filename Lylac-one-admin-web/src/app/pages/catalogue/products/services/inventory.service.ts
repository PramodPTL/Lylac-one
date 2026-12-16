import { Injectable } from '@angular/core';
import { CrudService } from '../../../shared/services/crud.service';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';

@Injectable({
  providedIn: 'root',
})
export class InventoryService {

  constructor(
    private crudService: CrudService,
  ) {
  }

  getListOfInventories(idProduct, params): Observable<any> {
    // The backend lists by product id on /private/product/inventory?productId=; /{sku}/inventory expects a SKU.
    return this.crudService.get(`/v1/private/product/inventory`, { ...params, productId: idProduct });
  }

  createInventory(productId, inventory): Observable<any> {
    return this.crudService.post(`/v1/private/product/${productId}/inventory`, inventory);
  }

  getInventoryById(id, idInventory): Observable<any> {
    // The backend has no get-inventory-by-id endpoint: read the product's inventories and pick the one requested.
    const params = {
      lang: '_all',
      productId: id,
      count: 1000,
      page: 0,
    };
    return this.crudService.get(`/v1/private/product/inventory`, params).pipe(
      map((res) => (res.items || []).find((inv) => `${inv.id}` === `${idInventory}`)),
    );
  }

  deleteProduct(productId, id): Observable<any> {
    return this.crudService.delete(`/v1/private/product/${productId}/inventory/${id}`);
  }

  updateInventory(idProduct, idInventory, inventory): Observable<any> {
    return this.crudService.put(`/v1/private/product/${idProduct}/inventory/${idInventory}`, inventory);
  }

}
