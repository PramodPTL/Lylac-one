import { ComponentFixture, TestBed } from '@angular/core/testing';
import { RouterModule } from '@angular/router';
import { NbEvaIconsModule } from '@nebular/eva-icons';
import { ToastrService } from 'ngx-toastr';
import { of } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { CrudService } from '../../shared/services/crud.service';
import { StorefrontFeaturesService } from '../../shared/services/storefront-features.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { SharedUiModule } from '../../shared/ui/shared-ui.module';
import { Offer } from './offer-form';
import { StoreOffersComponent } from './store-offers.component';

describe('StoreOffersComponent', () => {
  let crud: jasmine.SpyObj<CrudService>;
  let confirm: jasmine.SpyObj<ConfirmService>;
  let fixture: ComponentFixture<StoreOffersComponent>;

  const offer: Offer = {
    id: 7, code: 'SAVE10', title: 'Ten off', kind: 'PERCENT', value: 10, startsAt: '2027-01-01T00:00',
    endsAt: '2027-02-01T00:00', status: 'ACTIVE', live: true, usedCount: 2, categoryIds: [4],
  };
  const open = (on = true) => {
    TestBed.configureTestingModule(adminTestingModule(StoreOffersComponent, {
      imports: [RouterModule, SharedUiModule, NbEvaIconsModule],
      providers: [
        { provide: CrudService, useValue: crud },
        { provide: ConfirmService, useValue: confirm },
        { provide: StorefrontFeaturesService, useValue: { isOn: () => of(on) } },
        { provide: ToastrService, useValue: jasmine.createSpyObj('ToastrService', ['success', 'error']) },
      ],
    }));
    fixture = TestBed.createComponent(StoreOffersComponent);
    fixture.detectChanges();
    return fixture.componentInstance;
  };

  beforeEach(() => {
    signInTestAdmin({ isAdmin: true });
    crud = jasmine.createSpyObj('CrudService', { get: of({ offers: [offer] }), put: of({}), post: of({}) });
    confirm = jasmine.createSpyObj('ConfirmService', { ask: of(true) });
  });
  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('asks the API for nothing and offers no button while offers are off', () => {
    open(false);
    expect(crud.get).not.toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('button')).toBeNull();
  });

  it('lists the offers with their state', () => {
    open();
    const row = fixture.nativeElement.querySelector('tbody tr').textContent;
    expect(row).toContain('SAVE10');
    expect(row).toContain('10%');
    expect(row).toContain('OFFERS.LIVE');
  });

  it('keeps the money fields of a used offer closed and still sends them', () => {
    const page = open();
    page.startEdit(offer);
    expect(page.form.get('value').disabled).toBeTrue();
    page.form.patchValue({ title: 'Ten percent off' });
    page.save();

    const [url, body] = crud.put.calls.mostRecent().args as [string, Offer];
    expect(url).toBe('/v1/private/offers/7');
    expect(body.title).toBe('Ten percent off');
    expect(body.value).toBe(10);
    expect(body.categoryIds).toEqual([4]);
  });

  it('says what is wrong and sends nothing', () => {
    const page = open();
    page.startCreate();
    page.save();
    expect(page.problem).toBe('OFFERS.RULE_CODE');
    expect(crud.post).not.toHaveBeenCalled();
  });

  it('adds and removes a category', () => {
    const page = open();
    page.startCreate();
    page.choose(4, true);
    page.choose(5, true);
    page.choose(4, false);
    expect(page.form.value.categoryIds).toEqual([5]);
  });

  it('ends an offer only after a yes', () => {
    const page = open();
    confirm.ask.and.returnValue(of(false));
    page.endNow(offer);
    expect(crud.put).not.toHaveBeenCalled();

    confirm.ask.and.returnValue(of(true));
    page.endNow(offer);
    expect((crud.put.calls.mostRecent().args as any[])[1].status).toBe('ENDED');
  });
});
