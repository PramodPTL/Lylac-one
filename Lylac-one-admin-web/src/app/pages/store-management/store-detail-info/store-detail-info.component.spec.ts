import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, Router, RouterModule } from '@angular/router';
import { ToastrService } from 'ngx-toastr';
import { BehaviorSubject, of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { CurrentStoreService } from '../../shared/services/current-store.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { StoreService } from '../services/store.service';
import { StoreDetailInfoComponent } from './store-detail-info.component';

describe('StoreDetailInfoComponent', () => {
  let stores: jasmine.SpyObj<StoreService>;
  let current: jasmine.SpyObj<CurrentStoreService>;
  let confirm: jasmine.SpyObj<ConfirmService>;

  const open = (code: string | null, roles: Record<string, boolean> = { isSuperadmin: true }) => {
    signInTestAdmin(roles);
    TestBed.configureTestingModule(adminTestingModule(StoreDetailInfoComponent, {
      imports: [RouterModule],
      providers: [
        { provide: StoreService, useValue: stores },
        { provide: CurrentStoreService, useValue: current },
        { provide: ConfirmService, useValue: confirm },
        { provide: ToastrService, useValue: jasmine.createSpyObj('ToastrService', ['success', 'error']) },
        {
          provide: ActivatedRoute,
          useValue: { paramMap: new BehaviorSubject(convertToParamMap(code ? { code } : {})), snapshot: {} },
        },
      ],
    }));
    const fixture = TestBed.createComponent(StoreDetailInfoComponent);
    fixture.detectChanges();
    return { page: fixture.componentInstance, el: fixture.nativeElement as HTMLElement };
  };

  beforeEach(() => {
    stores = jasmine.createSpyObj('StoreService', ['getStore', 'deleteStore']);
    stores.getStore.and.callFake((code: string) => of({ code, name: `Store ${code}`, profile: {} }));
    stores.deleteStore.and.returnValue(of(null));
    current = jasmine.createSpyObj('CurrentStoreService', ['liveUrl', 'refresh']);
    current.refresh.and.returnValue(of(null));
    confirm = jasmine.createSpyObj('ConfirmService', ['ask']);
    confirm.ask.and.returnValue(of(true));
  });

  afterEach(signOutTestAdmin);

  it('links the platform admin to the orders and products of the opened store', () => {
    const { el } = open('citycare');
    const links = Array.from(el.querySelectorAll('.ly-ways a')).map(a => a.getAttribute('href'));
    expect(links).toContain('/pages/orders?store=citycare');
    expect(links).toContain('/pages/catalogue/products?store=citycare');
    expect(links).toContain('/pages/store-management/store-landing/citycare');
  });

  it('opens your own store without a code, and shows no lists of other roles to store staff', () => {
    const { page, el } = open(null, { isAdminStore: true });
    expect(stores.getStore).toHaveBeenCalledWith('TEST_STORE');
    expect(el.querySelector('.ly-ways a[href*="orders"]')).toBeNull();
    expect(page.canDelete).toBeFalse();
  });

  it('lets only the platform admin delete, and not the default store or their own', () => {
    expect(open('citycare').page.canDelete).toBeTrue();
    TestBed.resetTestingModule();
    expect(open('DEFAULT').page.canDelete).toBeFalse();
    TestBed.resetTestingModule();
    expect(open('TEST_STORE').page.canDelete).toBeFalse();
    TestBed.resetTestingModule();
    expect(open('citycare', { isAdmin: true }).page.canDelete).toBeFalse();
  });

  it('deletes after a confirmation and goes back to the list', () => {
    const { page } = open('citycare');
    const go = spyOn(TestBed.inject(Router), 'navigate');
    page.remove();
    expect(stores.deleteStore).toHaveBeenCalledWith('citycare');
    expect(go).toHaveBeenCalledWith(['/pages/store-management/stores-list']);
  });

  it('refreshes the header only when your own store was saved', () => {
    open('citycare').page.saved();
    expect(current.refresh).not.toHaveBeenCalled();
    TestBed.resetTestingModule();
    open(null).page.saved();
    expect(current.refresh).toHaveBeenCalled();
  });

  it('offers a retry when the store cannot be read', () => {
    stores.getStore.and.returnValue(throwError(() => new Error('500')));
    expect(open('citycare').el.querySelector('ngx-error-state')).toBeTruthy();
  });
});
