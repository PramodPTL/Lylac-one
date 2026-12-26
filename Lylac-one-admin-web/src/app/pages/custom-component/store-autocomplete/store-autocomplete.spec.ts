import { of } from 'rxjs';
import { storeAutoCompleteComponent } from './store-autocomplete';

describe('storeAutoCompleteComponent', () => {
  function create(isSuperadmin: boolean) {
    const storeService = jasmine.createSpyObj('StoreService', ['getListOfStores']);
    storeService.getListOfStores.and.returnValue(of({ data: [{ code: 'DEFAULT' }, { code: 'ABC' }] }));
    const storageService = jasmine.createSpyObj('StorageService', ['getUserRoles']);
    storageService.getUserRoles.and.returnValue({ isSuperadmin });
    const translate = jasmine.createSpyObj('TranslateService', ['instant']);
    const component = new storeAutoCompleteComponent(storeService, translate, storageService);
    component.ngOnInit();
    return { component, storeService };
  }

  it('lets a superadmin load the all-stores list', () => {
    const { component, storeService } = create(true);
    component.searchStore();
    expect(storeService.getListOfStores).toHaveBeenCalledWith({ code: 'DEFAULT' });
    expect(component._stores).toEqual(['DEFAULT', 'ABC']);
  });

  it('never calls the all-stores API for a store owner', () => {
    const { component, storeService } = create(false);
    component.searchStore();
    expect(storeService.getListOfStores).not.toHaveBeenCalled();
    expect(component._stores).toEqual([]);
    expect(component.isSuperadmin).toBeFalse();
  });

  it('reports a chosen store, not the empty value it starts with', () => {
    const { component } = create(true);
    const chosen: string[] = [];
    component.onStore.subscribe(code => chosen.push(code));
    [null, undefined, '', 'ABC'].forEach(value => component.onSelectStore(value));
    expect(chosen).toEqual(['ABC']);
  });
});
