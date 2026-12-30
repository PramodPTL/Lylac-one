import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, RouterModule } from '@angular/router';
import { NbEvaIconsModule } from '@nebular/eva-icons';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { SharedUiModule } from '../../shared/ui/shared-ui.module';
import { StoreService } from '../services/store.service';
import { StoreDirectoryComponent } from './store-directory.component';

describe('StoreDirectoryComponent', () => {
  let stores: jasmine.SpyObj<StoreService>;
  let toastr: jasmine.SpyObj<ToastrService>;
  let fixture: ComponentFixture<StoreDirectoryComponent>;

  const open = (roles: Record<string, boolean> = { isAdmin: true }) => {
    signInTestAdmin(roles);
    TestBed.configureTestingModule(adminTestingModule(StoreDirectoryComponent, {
      imports: [RouterModule, SharedUiModule, NbEvaIconsModule],
      providers: [
        { provide: StoreService, useValue: stores },
        { provide: ToastrService, useValue: toastr },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ code: 'CITY' }) } } },
      ],
    }));
    fixture = TestBed.createComponent(StoreDirectoryComponent);
    fixture.detectChanges();
    return fixture.componentInstance;
  };
  const button = (): HTMLButtonElement => fixture.nativeElement.querySelector('.ly-card button');
  const status = (): string => fixture.nativeElement.querySelector('[role=status]').textContent;

  beforeEach(() => {
    toastr = jasmine.createSpyObj('ToastrService', ['success', 'error']);
    stores = jasmine.createSpyObj('StoreService', {
      getDirectoryListing: of({ listed: false, since: null }),
      updateDirectoryListing: of({ listed: true, since: '2026-12-31T05:00:00Z' }),
    });
  });
  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('lists the store in the address, and takes it off again', () => {
    open();
    expect(status()).toContain('NOT_LISTED');
    button().click();
    fixture.detectChanges();
    expect(stores.updateDirectoryListing).toHaveBeenCalledOnceWith('CITY', true);
    expect(status()).not.toContain('NOT_LISTED');

    button().click();
    expect(stores.updateDirectoryListing.calls.mostRecent().args).toEqual(['CITY', false]);
  });

  it('keeps the shown state when the change fails', () => {
    stores.updateDirectoryListing.and.returnValue(throwError(() => ({ status: 500 })));
    open();
    button().click();
    fixture.detectChanges();
    expect(toastr.error).toHaveBeenCalled();
    expect(status()).toContain('NOT_LISTED');
    expect(button().disabled).toBeFalse();
  });

  it('offers no change when the setting could not be read', () => {
    stores.getDirectoryListing.and.returnValue(throwError(() => ({ status: 500 })));
    open();
    expect(fixture.nativeElement.querySelector('ngx-error-state')).not.toBeNull();
    expect(button()).toBeNull();
  });

  it('leads a platform admin back to the store', () => {
    expect(open({ isSuperadmin: true }).back.link).toEqual(['/pages/store-management/store', 'CITY']);
  });
});
