import { of } from 'rxjs';
import { ProductService } from './product.service';

describe('ProductService store context', () => {
  let crud: jasmine.SpyObj<any>;
  let service: ProductService;

  beforeEach(() => {
    crud = jasmine.createSpyObj('CrudService', ['get', 'post', 'patch', 'delete', 'put']);
    Object.values<any>(crud).forEach((spy) => spy.and.returnValue(of({})));
    const storage = jasmine.createSpyObj('StorageService', ['getMerchant']);
    storage.getMerchant.and.returnValue('MY_STORE');
    service = new ProductService(crud, storage);
  });

  // without ?store= the backend resolves DEFAULT and refuses a store owner (401 -> admin web logs out)
  it('sends the store on product types', () => {
    service.getProductTypes().subscribe();
    expect(crud.get).toHaveBeenCalledWith('/v1/private/product/types', { store: 'MY_STORE' });
  });

  it('sends the store on the SKU uniqueness check', () => {
    service.checkProductSku('SKU1').subscribe();
    expect(crud.get).toHaveBeenCalledWith('/v1/private/product/unique', { store: 'MY_STORE', code: 'SKU1' });
  });

  it('sends the store on delete and category changes', () => {
    service.deleteProduct(5).subscribe();
    expect(crud.delete).toHaveBeenCalledWith('/v1/private/product/5', { params: { store: 'MY_STORE' } });
    service.addProductToCategory(5, 2).subscribe();
    expect(crud.post).toHaveBeenCalledWith('/v1/private/product/5/category/2', {}, { params: { store: 'MY_STORE' } });
    service.removeProductFromCategory(5, 2).subscribe();
    expect(crud.delete).toHaveBeenCalledWith('/v1/private/product/5/category/2', { params: { store: 'MY_STORE' } });
  });

  it('sends the store on the table quick update and definition lookup', () => {
    service.updateProductFromTable(5, { available: true, price: 1, quantity: 2 }).subscribe();
    expect(crud.patch).toHaveBeenCalledWith('/v1/private/product/5', jasmine.any(Object), { params: { store: 'MY_STORE' } });
    service.getProductDefinitionById(5).subscribe();
    expect(crud.get).toHaveBeenCalledWith('/v2/private/product/5', { store: 'MY_STORE', lang: '_all' });
  });

  it('reads and links products in another store when one is given', () => {
    service.getProductById('5').subscribe();
    expect(crud.get).toHaveBeenCalledWith('/v1/product/5', { lang: '_all' });
    service.getProductById('5', 'OTHER').subscribe();
    expect(crud.get).toHaveBeenCalledWith('/v1/product/5', { lang: '_all', store: 'OTHER' });
    service.getProductTypes('OTHER').subscribe();
    expect(crud.get).toHaveBeenCalledWith('/v1/private/product/types', { store: 'OTHER' });

    const params = { store: 'OTHER', type: 'RELATED_ITEM' };
    service.getRelations(5, 'RELATED_ITEM', 'OTHER').subscribe();
    expect(crud.get).toHaveBeenCalledWith('/v1/private/product/5/related', params);
    service.addRelation(5, 8, 'RELATED_ITEM', 'OTHER').subscribe();
    expect(crud.post).toHaveBeenCalledWith('/v1/private/product/5/related/8', null, { params });
    service.removeRelation(5, 8, 'RELATED_ITEM', 'OTHER').subscribe();
    expect(crud.delete).toHaveBeenCalledWith('/v1/private/product/5/related/8', { params });
    service.searchProducts('balm', 'OTHER').subscribe();
    expect(crud.get).toHaveBeenCalledWith('/v2/products', { store: 'OTHER', name: 'balm', lang: 'en', count: '10' });
  });

  it('changes one value in the list with the others as they are at this moment', () => {
    crud.get.and.returnValue(of({ visible: true, inventory: { quantity: 7, price: '32.00' } }));
    let now: any;
    service.changeInList(5, { available: false }, 'OTHER').subscribe(answer => now = answer);
    expect(crud.get).toHaveBeenCalledWith('/v2/private/product/5', { store: 'OTHER', lang: '_all' });
    expect(crud.patch).toHaveBeenCalledOnceWith(
      '/v1/private/product/5', { available: false, quantity: 7 }, { params: { store: 'OTHER' } });
    expect(now).toEqual({ available: false, quantity: 7 });

    service.changeInList(5, { price: 30 }).subscribe();
    expect(crud.patch).toHaveBeenCalledWith(
      '/v1/private/product/5', { available: true, quantity: 7, price: 30 }, { params: { store: 'MY_STORE' } });
  });
});
