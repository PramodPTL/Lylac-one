import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { ToastrService } from 'ngx-toastr';
import { of } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { StoreService } from '../services/store.service';
import { StoreStockComponent } from './store-stock.component';

describe('StoreStockComponent', () => {
  let stores: jasmine.SpyObj<StoreService>;
  let confirm: jasmine.SpyObj<ConfirmService>;
  let fixture: ComponentFixture<StoreStockComponent>;

  const open = (roles: Record<string, boolean> = { isAdmin: true }) => {
    signInTestAdmin(roles);
    TestBed.configureTestingModule(adminTestingModule(StoreStockComponent, {
      providers: [
        { provide: StoreService, useValue: stores },
        { provide: ConfirmService, useValue: confirm },
        { provide: ToastrService, useValue: jasmine.createSpyObj('ToastrService', ['success', 'error']) },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ code: 'CITY' }) } } },
      ],
    }));
    fixture = TestBed.createComponent(StoreStockComponent);
    fixture.detectChanges();
    return fixture.componentInstance;
  };

  beforeEach(() => {
    stores = jasmine.createSpyObj('StoreService', {
      getStockSettings: of({ lowStockThreshold: 5, keySet: true }),
      importStockCsv: of({ received: 2, updated: 1, notFound: ['X1'] }),
      newStockKey: of({ key: 'k-123', created: null }),
    });
    confirm = jasmine.createSpyObj('ConfirmService', { ask: of(true) });
  });
  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('imports counts into the store in the address and names what was skipped', () => {
    const page = open();
    expect(page.canImport).toBeFalse();

    page.csv = 'sku,quantity\nPARA-500,12\nX1,3';
    page.importCounts();
    expect(stores.importStockCsv).toHaveBeenCalledWith('CITY', page.csv, '');
    expect(page.skipped).toEqual([{ key: 'NOT_FOUND', skus: ['X1'] }]);
  });

  it('replaces the key only after a yes, because the old one stops working', () => {
    const page = open();
    confirm.ask.and.returnValue(of(false));
    page.makeKey();
    expect(stores.newStockKey).not.toHaveBeenCalled();
    expect(confirm.ask.calls.mostRecent().args[0].danger).toBeTrue();

    confirm.ask.and.returnValue(of(true));
    page.makeKey();
    expect(page.newKey).toBe('k-123');
  });

  it('keeps the key from staff who may not manage it', () => {
    open({ isAdminStore: true });

    expect(fixture.nativeElement.textContent).not.toContain('STORE_STOCK.KEY_TITLE');
    expect(fixture.nativeElement.textContent).toContain('STORE_STOCK.IMPORT_TITLE');
  });
});
