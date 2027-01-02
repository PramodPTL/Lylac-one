import { TestBed } from '@angular/core/testing';
import { ToastrService } from 'ngx-toastr';
import { of } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { ConfigService } from '../../shared/services/config.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { StoreService } from '../services/store.service';
import { StoreFormComponent } from './store-form.component';

const CITY = {
  id: 2, code: 'citycare', name: 'City Care', phone: '1', email: 'a@b.test', currency: 'INR', weight: 'KG',
  dimension: 'CM', defaultLanguage: 'en', supportedLanguages: [{ code: 'en' }], currencyFormatNational: true,
  inBusinessSince: '2020-02-01', retailer: false, useCache: true,
  address: { address: 'Road 1', city: 'Jodhpur', postalCode: '342001', country: 'IN', stateProvince: 'Rajasthan' },
  profile: { slug: 'city-care', drugLicenseNumber: 'RJ-1', description: 'Our text' },
};
const OWN = {
  ...CITY, id: 1, code: 'DEFAULT', name: 'Platform', currency: 'CAD', weight: 'LB',
  address: { country: 'CA', stateProvince: 'QC' }, supportedLanguages: [{ code: 'es' }], defaultLanguage: 'es',
};

describe('StoreFormComponent', () => {
  let stores: jasmine.SpyObj<StoreService>;
  let confirm: jasmine.SpyObj<ConfirmService>;
  let toastr: jasmine.SpyObj<ToastrService>;

  const open = (store: any, roles: Record<string, boolean> = { isSuperadmin: true }) => {
    signInTestAdmin(roles);
    const config = jasmine.createSpyObj('ConfigService', ['getListOfCountries', 'getListOfSupportedCurrency',
      'getWeightAndSizes', 'getListOfZonesProvincesByCountry', 'getListOfGlobalLanguages']);
    config.getListOfCountries.and.returnValue(of([{ code: 'IN', name: 'India' }, { code: 'CA', name: 'Canada' }]));
    config.getListOfSupportedCurrency.and.returnValue(of([{ code: 'INR' }, { code: 'CAD' }]));
    config.getWeightAndSizes.and.returnValue(of({ weights: ['KG', 'LB'], measures: ['CM', 'IN'] }));
    config.getListOfZonesProvincesByCountry.and.returnValue(of([{ code: 'Goa', name: 'Goa' }]));
    config.getListOfGlobalLanguages.and.returnValue([{ code: 'es' }, { code: 'en' }]);
    TestBed.configureTestingModule(adminTestingModule(StoreFormComponent, {
      providers: [
        { provide: ConfigService, useValue: config },
        { provide: StoreService, useValue: stores },
        { provide: ConfirmService, useValue: confirm },
        { provide: ToastrService, useValue: toastr },
      ],
    }));
    const fixture = TestBed.createComponent(StoreFormComponent);
    fixture.componentRef.setInput('store', store);
    fixture.detectChanges();
    return { form: fixture.componentInstance, el: fixture.nativeElement as HTMLElement, fixture };
  };

  beforeEach(() => {
    stores = jasmine.createSpyObj('StoreService',
      ['getStore', 'getListOfStores', 'checkIfStoreExist', 'createStore', 'updateStore']);
    stores.getStore.and.returnValue(of(OWN));
    stores.getListOfStores.and.returnValue(of({
      data: [{ ...OWN, retailer: true }, { ...CITY, retailer: true }, { code: 'x', name: 'X' }],
    }));
    stores.checkIfStoreExist.and.returnValue(of({ exists: false }));
    stores.createStore.and.returnValue(of(null));
    stores.updateStore.and.returnValue(of(null));
    confirm = jasmine.createSpyObj('ConfirmService', ['ask']);
    toastr = jasmine.createSpyObj('ToastrService', ['success', 'error']);
  });

  afterEach(signOutTestAdmin);

  it('takes an FSSAI number of 14 digits, or none', () => {
    const { form } = open(CITY);
    const fssai = form.form.get('profile.fssaiNumber');
    expect(fssai.valid).toBeTrue();
    fssai.setValue('1234');
    form.save();
    expect(stores.updateStore).not.toHaveBeenCalled();
    fssai.setValue('12345678901234');
    form.save();
    expect(stores.updateStore.calls.mostRecent().args[0].profile.fssaiNumber).toBe('12345678901234');
  });

  it('keeps an edited store\'s own country, currency and units, not those of the signed-in store', () => {
    const { form } = open(CITY);
    form.form.get('phone').setValue('2');
    form.save();
    const sent = stores.updateStore.calls.mostRecent().args[0];
    expect(sent).toEqual(jasmine.objectContaining({
      code: 'citycare', phone: '2', currency: 'INR', weight: 'KG', supportedLanguages: ['en'], defaultLanguage: 'en',
      useCache: true, currencyFormatNational: true, retailer: false,
    }));
    expect(sent.address).toEqual(CITY.address);
  });

  it('leaves the texts of the storefront page out, so they stay as they are', () => {
    const { form } = open(CITY);
    form.save();
    expect('description' in stores.updateStore.calls.mostRecent().args[0].profile).toBeFalse();
  });

  it('shows a stored state that is not in the list', () => {
    const { form, el } = open(CITY);
    expect(form.otherProvince).toBe('Rajasthan');
    expect((el.querySelector('#store-state') as HTMLSelectElement).value).toBe('Rajasthan');
  });

  it('clears the state when another country is chosen', () => {
    const { form } = open(CITY);
    form.countryChosen();
    expect(form.form.get('address.stateProvince').value).toBe('');
  });

  it('starts a new store with the formats of the signed-in store', () => {
    const { form } = open(undefined);
    expect(form.form.value).toEqual(jasmine.objectContaining({
      name: '', code: '', currency: 'CAD', weight: 'LB', supportedLanguages: ['es'],
    }));
    expect(form.form.get('address.country').value).toBe('CA');
    expect(form.dirty).toBeFalse();
  });

  it('makes a new store and reports its code', () => {
    const { form } = open(undefined);
    let made = '';
    form.saved.subscribe(code => made = code);
    form.form.patchValue({ name: ' New ', code: 'new1', phone: '1', email: 'a@b.test',
      address: { address: 'A', city: 'B', postalCode: '1' } });
    form.save();
    const sent = stores.createStore.calls.mostRecent().args[0];
    expect(sent.name).toBe('New');
    expect('slug' in sent).toBeFalse();
    expect(made).toBe('new1');
  });

  it('does not make a store whose code is taken', () => {
    stores.checkIfStoreExist.and.returnValue(of({ exists: true }));
    const { form } = open(undefined);
    form.form.patchValue({ name: 'New', code: 'new1', phone: '1', email: 'a@b.test',
      address: { address: 'A', city: 'B', postalCode: '1' } });
    form.save();
    expect(stores.createStore).not.toHaveBeenCalled();
    expect(form.codeTaken).toBeTrue();
  });

  it('sends nothing while a required field is empty', () => {
    const { form, el, fixture } = open(CITY);
    form.form.get('phone').setValue('');
    form.save();
    fixture.detectChanges();
    expect(stores.updateStore).not.toHaveBeenCalled();
    expect(el.textContent).toContain('STORE_FORM.PHONE_REQUIRED');
  });

  it('works for store staff, who may not list stores, choose a parent or change the web address', () => {
    const { form, el } = open(CITY, { isAdminStore: true });
    expect(stores.getListOfStores).not.toHaveBeenCalled();
    expect(form.loading).toBeFalse();
    expect(el.querySelector('#store-parent')).toBeNull();
    form.save();
    const sent = stores.updateStore.calls.mostRecent().args[0];
    expect('slug' in sent).toBeFalse();
    expect('retailerStore' in sent).toBeFalse();
  });

  it('offers other retailers as the parent, but not to a retailer itself', () => {
    const { form } = open(CITY);
    expect(form.retailers.map(s => s.code)).toEqual(['DEFAULT']);
    expect(form.form.get('retailerStore').enabled).toBeTrue();
    form.form.get('retailer').setValue(true);
    form.parentAllowed();
    expect(form.form.get('retailerStore').disabled).toBeTrue();
  });

  it('asks before leaving with unsaved changes only', () => {
    confirm.ask.and.returnValue(of(false));
    const { form } = open(CITY);
    let left: boolean;
    form.canLeave().subscribe(ok => left = ok);
    expect(left).toBeTrue();
    form.toggleLanguage('es');
    form.canLeave().subscribe(ok => left = ok);
    expect(left).toBeFalse();
  });
});
