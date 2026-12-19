import { Injectable } from '@angular/core';
import { CrudService } from '../../../shared/services/crud.service';
import { Observable } from 'rxjs';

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
    const params = {
      lang: '_all',
    };
    return this.crudService.get(`/v1/private/product/${id}/inventory/${idInventory}`, params);
  }

  deleteProduct(productId, id): Observable<any> {
    return this.crudService.delete(`/v1/private/product/${productId}/inventory/${id}`);
  }

  updateInventory(idProduct, idInventory, inventory): Observable<any> {
    return this.crudService.put(`/v1/private/product/${idProduct}/inventory/${idInventory}`, inventory);
  }

}
