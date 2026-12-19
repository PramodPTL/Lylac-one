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
    return this.crudService.get(`/v1/private/product/inventory`, { ...params, productId: idProduct });
  }

  createInventory(inventory): Observable<any> {
    return this.crudService.post(`/v1/private/product/${inventory.productId}/inventory`, inventory);
  }

  getInventoryById(id, idInventory): Observable<any> {
    const params = {
      lang: '_all',
    };
    return this.crudService.get(`/v1/private/product/${id}/inventory/${idInventory}`, params);
  }

  deleteInventory(idProduct, idInventory): Observable<any> {
    return this.crudService.delete(`/v1/private/product/${idProduct}/inventory/${idInventory}`);
  }

  updateInventory(idProduct, idInventory, inventory): Observable<any> {
    return this.crudService.put(`/v1/private/product/${idProduct}/inventory/${idInventory}`, inventory);
  }

}
