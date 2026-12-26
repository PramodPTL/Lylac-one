import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, Router, RouterModule } from '@angular/router';
import { ToastrService } from 'ngx-toastr';
import { BehaviorSubject, of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { StoreService } from '../services/store.service';
import { StoresListComponent } from './stores-list.component';

describe('StoresListComponent', () => {
  let stores: jasmine.SpyObj<StoreService>;
  let confirm: jasmine.SpyObj<ConfirmService>;
  let params: BehaviorSubject<any>;

  const open = (query: Record<string, string> = {}, roles: Record<string, boolean> = { isSuperadmin: true }) => {
    signInTestAdmin(roles);
    params = new BehaviorSubject(convertToParamMap(query));
    TestBed.configureTestingModule(adminTestingModule(StoresListComponent, {
      imports: [RouterModule],
      providers: [
        { provide: StoreService, useValue: stores },
        { provide: ConfirmService, useValue: confirm },
        { provide: ToastrService, useValue: jasmine.createSpyObj('ToastrService', ['success', 'error']) },
        { provide: ActivatedRoute, useValue: { queryParamMap: params } },
      ],
    }));
    const fixture = TestBed.createComponent(StoresListComponent);
    fixture.detectChanges();
    return { list: fixture.componentInstance, el: fixture.nativeElement as HTMLElement };
  };

  beforeEach(() => {
    stores = jasmine.createSpyObj('StoreService', ['getListOfStores', 'deleteStore']);
    stores.getListOfStores.and.returnValue(of({ recordsTotal: 21, data: [{ code: 'citycare', name: 'City Care' }] }));
    stores.deleteStore.and.returnValue(of(null));
    confirm = jasmine.createSpyObj('ConfirmService', ['ask']);
    confirm.ask.and.returnValue(of(true));
  });

  afterEach(signOutTestAdmin);

  it('reads the search and page from the address', () => {
    open({ q: 'City', page: '2' });
    expect(stores.getListOfStores)
      .toHaveBeenCalledWith({ store: 'TEST_STORE', count: 20, page: 1, name: 'City' });
  });

  it('offers creating and deleting to the platform admin only', () => {
    const { list, el } = open();
    expect(el.querySelector('a[href="/pages/store-management/create-store"]')).toBeTruthy();
    const may = (code: string) => list.actions[0].when({ code });
    expect([may('citycare'), may('DEFAULT'), may('TEST_STORE')]).toEqual([true, false, false]);
    TestBed.resetTestingModule();
    const owner = open({}, { isAdmin: true });
    expect(owner.el.querySelector('a[href*="create-store"]')).toBeNull();
    expect(owner.list.actions).toEqual([]);
  });

  it('goes back a page after deleting the last store of a page', () => {
    const { list } = open({ page: '2' });
    const go = spyOn(TestBed.inject(Router), 'navigate');
    list.remove(list.stores[0]);
    expect(stores.deleteStore).toHaveBeenCalledWith('citycare');
    expect(go.calls.mostRecent().args[1].queryParams).toEqual({ page: 1 });
  });

  it('deletes nothing without a confirmation', () => {
    confirm.ask.and.returnValue(of(false));
    const { list } = open();
    list.remove(list.stores[0]);
    expect(stores.deleteStore).not.toHaveBeenCalled();
  });

  it('says when the list could not be loaded, and loads again', () => {
    stores.getListOfStores.and.returnValue(throwError(() => new Error('500')));
    const { list } = open();
    expect(list.failed).toBeTrue();
    stores.getListOfStores.and.returnValue(of({ recordsTotal: 0, data: [] }));
    list.reload();
    expect(list.failed).toBeFalse();
  });
});
