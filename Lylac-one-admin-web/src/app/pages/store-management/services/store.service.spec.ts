import { of } from 'rxjs';

import { StoreService } from './store.service';

describe('StoreService store names', () => {
  const crud = jasmine.createSpyObj('CrudService', ['get']);
  crud.get.and.returnValue(of([]));
  const service = new StoreService(crud);

  // an empty store reads as DEFAULT on the server, which a pharmacy owner may not use
  it('leaves an empty store out, so the signed-in store is named', () => {
    service.getListOfMerchantStoreNames({ store: '' });
    expect(crud.get).toHaveBeenCalledWith('/v1/private/stores/names', {});
  });

  it('keeps a store the caller names', () => {
    service.getListOfMerchantStoreNames({ store: 'S', count: 5 });
    expect(crud.get).toHaveBeenCalledWith('/v1/private/stores/names', { count: 5, store: 'S' });
  });
});

describe('StoreService changeProfile', () => {
  it('sends back what the API resets when it is left out', () => {
    const crud = jasmine.createSpyObj('CrudService', ['get', 'put']);
    crud.get.and.returnValue(of({
      code: 'CITY', name: 'Old', email: 'a@b.test', phone: '1', currency: 'INR', currencyFormatNational: true,
      useCache: true, retailer: true, address: { city: 'Jodhpur' }, profile: { slug: 'city', gstNumber: 'G' },
    }));
    crud.put.and.returnValue(of(null));
    new StoreService(crud).changeProfile('CITY', 'New', { description: 'Text' }).subscribe();
    expect(crud.get).toHaveBeenCalledOnceWith('/v1/merchant/store/CITY');
    expect(crud.put).toHaveBeenCalledOnceWith('/v1/private/store/CITY', {
      code: 'CITY', name: 'New', email: 'a@b.test', phone: '1', currency: 'INR', currencyFormatNational: true,
      useCache: true, retailer: true, profile: { description: 'Text' },
    });
  });
});
