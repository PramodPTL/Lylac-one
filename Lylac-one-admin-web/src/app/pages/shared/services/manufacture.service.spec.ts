import { of } from 'rxjs';
import { ManufactureService } from './manufacture.service';

describe('ManufactureService', () => {
  const setUp = (pages: object[]) => {
    const crud = jasmine.createSpyObj('CrudService', ['get']);
    crud.get.and.callFake((_path: string, params: { page: number }) => of(pages[params.page]));
    const storage = jasmine.createSpyObj('StorageService', ['getMerchant']);
    storage.getMerchant.and.returnValue('MY_STORE');
    return { crud, service: new ManufactureService(crud, storage) };
  };

  it('asks for the manufacturers of the current store, not DEFAULT', () => {
    const { crud, service } = setUp([{ manufacturers: [], totalPages: 1 }]);

    service.getManufacturers().subscribe();

    expect(crud.get).toHaveBeenCalledOnceWith('/v1/manufacturers/', { store: 'MY_STORE', page: 0, count: 200 });
  });

  it('reads every page, not only the first', () => {
    const { service } = setUp([
      { manufacturers: [{ code: 'A' }], totalPages: 2 },
      { manufacturers: [{ code: 'B' }], totalPages: 2 },
    ]);
    let codes: string[];

    service.getManufacturers().subscribe(list => codes = list.map(m => m.code));

    expect(codes).toEqual(['A', 'B']);
  });

  it('answers an empty list when the response has none', () => {
    const { service } = setUp([{}]);
    let list: unknown[];

    service.getManufacturers().subscribe(result => list = result);

    expect(list).toEqual([]);
  });
});
