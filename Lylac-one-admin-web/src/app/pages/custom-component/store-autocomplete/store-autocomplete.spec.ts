import { fakeAsync, tick } from '@angular/core/testing';
import { of } from 'rxjs';

import { storeAutoCompleteComponent } from './store-autocomplete';

describe('storeAutoCompleteComponent', () => {
  const create = (isSuperadmin: boolean, store?: string) => {
    const stores = jasmine.createSpyObj('StoreService', ['getListOfStores', 'getStore']);
    stores.getListOfStores.and.callFake(({ name }) =>
      of({ data: !name || name === 'Leaf' ? [{ code: 'greenleaf', name: 'Green Leaf' }] : [] }));
    stores.getStore.and.callFake((code: string) => of({ code, name: 'City Care' }));
    const storage = jasmine.createSpyObj('StorageService', ['getUserRoles']);
    storage.getUserRoles.and.returnValue({ isSuperadmin });
    const picker = new storeAutoCompleteComponent(stores, storage);
    picker.store = store;
    picker.ngOnInit();
    const chosen: string[] = [];
    picker.onStore.subscribe(code => chosen.push(code));
    return { picker, stores, chosen };
  };

  it('finds stores by name for a superadmin, whatever the capitals', fakeAsync(() => {
    const { picker, stores } = create(true);
    picker.type('leaf');
    tick(250);
    expect(stores.getListOfStores.calls.allArgs())
      .toEqual([[{ page: 0, count: 20, name: 'leaf' }], [{ page: 0, count: 20, name: 'Leaf' }]]);
    expect(picker.found).toEqual([{ code: 'greenleaf', label: 'Green Leaf (greenleaf)' }]);
  }));

  it('reports a store once it is chosen from the list, and nothing while typing', fakeAsync(() => {
    const { picker, chosen } = create(true, 'citycare');
    picker.type('Leaf');
    tick(250);
    expect(chosen).toEqual([]);
    picker.type('Green Leaf (greenleaf)');
    expect(chosen).toEqual(['greenleaf']);
    expect(picker.shown).toBe('Green Leaf (greenleaf)');
  }));

  it('shows the current store by name, and again when nothing was chosen', () => {
    const { picker, chosen } = create(true, 'citycare');
    expect(picker.shown).toBe('City Care (citycare)');
    const field = document.createElement('input');
    field.value = 'Gre';
    picker.leave(field);
    expect(field.value).toBe('City Care (citycare)');
    expect(chosen).toEqual([]);
  });

  it('never calls the all-stores API for a store owner', fakeAsync(() => {
    const { picker, stores } = create(false, 'citycare');
    picker.type('Leaf');
    tick(250);
    expect(stores.getListOfStores).not.toHaveBeenCalled();
    expect(stores.getStore).not.toHaveBeenCalled();
  }));
});
