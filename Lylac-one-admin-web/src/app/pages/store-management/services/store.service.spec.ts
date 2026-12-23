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
