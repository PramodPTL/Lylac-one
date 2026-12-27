import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, RouterModule } from '@angular/router';
import { NbEvaIconsModule } from '@nebular/eva-icons';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { SharedUiModule } from '../../shared/ui/shared-ui.module';
import { StoreService } from '../services/store.service';
import { EMPTY_CONFIG, EMPTY_ZONE } from './delivery-settings';
import { StoreDeliveryComponent } from './store-delivery.component';

describe('StoreDeliveryComponent', () => {
  let stores: jasmine.SpyObj<StoreService>;
  let confirm: jasmine.SpyObj<ConfirmService>;
  let fixture: ComponentFixture<StoreDeliveryComponent>;

  const settings = {
    deliveryConfig: { ...EMPTY_CONFIG, deliveryCharge: 40 },
    deliveryZones: [{ ...EMPTY_ZONE, zoneName: 'Kothrud', postalCode: '411038' }],
  };
  const open = (roles: Record<string, boolean> = { isAdmin: true }) => {
    signInTestAdmin(roles);
    TestBed.configureTestingModule(adminTestingModule(StoreDeliveryComponent, {
      imports: [RouterModule, SharedUiModule, NbEvaIconsModule],
      providers: [
        { provide: StoreService, useValue: stores },
        { provide: ConfirmService, useValue: confirm },
        { provide: ToastrService, useValue: jasmine.createSpyObj('ToastrService', ['success', 'error']) },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ code: 'CITY' }) } } },
      ],
    }));
    fixture = TestBed.createComponent(StoreDeliveryComponent);
    return fixture.componentInstance;
  };

  beforeEach(() => {
    stores = jasmine.createSpyObj('StoreService', {
      getDeliverySettings: of(settings), updateDeliverySettings: of(settings),
    });
    confirm = jasmine.createSpyObj('ConfirmService', { ask: of(false) });
  });
  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('saves the rules and zones of the store in the address', () => {
    const page = open();
    page.ngOnInit();
    page.config.patchValue({ deliveryCharge: 55 });
    page.form.markAsDirty();
    page.save();

    const [code, body] = stores.updateDeliverySettings.calls.mostRecent().args as [string, any];
    expect(code).toBe('CITY');
    expect(body.deliveryConfig.deliveryCharge).toBe(55);
    expect(body.deliveryZones[0].postalCode).toBe('411038');
    expect(page.form.dirty).toBeFalse();
  });

  it('does not save a PIN code that is in two zones', () => {
    const page = open();
    page.ngOnInit();
    page.addZone();
    page.zones.at(1).patchValue({ zoneName: 'Again', postalCode: '411 038' });
    page.save();

    expect(page.duplicateCodes).toEqual(['411038']);
    expect(stores.updateDeliverySettings).not.toHaveBeenCalled();
  });

  it('asks before leaving with changes', () => {
    const page = open();
    page.ngOnInit();
    page.canDeactivate().subscribe(leave => expect(leave).toBeTrue());

    page.removeZone(0);
    page.canDeactivate().subscribe(leave => expect(leave).toBeFalse());
    expect(confirm.ask).toHaveBeenCalledTimes(1);
  });

  it('shows no form after a failure, so nothing is saved over the real settings', () => {
    stores.getDeliverySettings.and.returnValue(throwError(() => ({ status: 500 })));
    open();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('ngx-error-state')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('form')).toBeNull();
  });

  it('leads a platform admin back to the store', () => {
    const page = open({ isSuperadmin: true });
    page.ngOnInit();

    expect(page.back.link).toEqual(['/pages/store-management/store', 'CITY']);
  });
});
