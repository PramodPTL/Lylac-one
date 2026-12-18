import { of } from 'rxjs';
import { ManufactureService } from './manufacture.service';

describe('ManufactureService', () => {
  it('asks for the manufacturers of the current store, not DEFAULT', () => {
    const crud = jasmine.createSpyObj('CrudService', ['get']);
    crud.get.and.returnValue(of({ manufacturers: [] }));
    const storage = jasmine.createSpyObj('StorageService', ['getMerchant']);
    storage.getMerchant.and.returnValue('MY_STORE');

    new ManufactureService(crud, storage).getManufacturers().subscribe();

    expect(crud.get).toHaveBeenCalledWith('/v1/manufacturers/', { store: 'MY_STORE' });
  });
});
