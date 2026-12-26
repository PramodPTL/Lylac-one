import { TestBed } from '@angular/core/testing';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { ConfigService } from '../../shared/services/config.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { CustomersService } from '../services/customer.service';
import { CustomerFormComponent } from './customer-form.component';

describe('CustomerFormComponent', () => {
  let customers: jasmine.SpyObj<CustomersService>;

  const billing = {
    firstName: 'Asha', lastName: 'Rao', phone: '9812345670', address: '4 Lake Road', city: 'Jodhpur',
    postalCode: '342001', company: '', country: 'IN', zone: '',
  };
  const config = { getListOfSupportedLanguages: () => of([{ code: 'fr' }, { code: 'hi' }]) };
  const open = (customer?: any, store?: string) => {
    signInTestAdmin();
    TestBed.configureTestingModule(adminTestingModule(CustomerFormComponent, {
      providers: [
        { provide: CustomersService, useValue: customers },
        { provide: ConfigService, useValue: config },
        { provide: ConfirmService, useValue: {} },
        { provide: ToastrService, useValue: jasmine.createSpyObj('ToastrService', ['success', 'error']) },
      ],
    }));
    const fixture = TestBed.createComponent(CustomerFormComponent);
    fixture.componentInstance.customer = customer;
    fixture.componentInstance.store = store;
    fixture.detectChanges();
    return fixture.componentInstance;
  };

  beforeEach(() => {
    customers = jasmine.createSpyObj('CustomersService', {
      getCountry: of([{ code: 'IN', name: 'India' }]), getZones: of([]),
      addCustomers: of({ id: 8 }), updateCustomers: of({ id: 7 }),
    });
  });
  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('sends nothing while something is missing', () => {
    const form = open();
    form.save();

    expect(customers.addCustomers).not.toHaveBeenCalled();
    expect(form.missing('billing', 'phone')).toBeTrue();
  });

  it('adds a customer in a language of the store, without a delivery address', () => {
    const form = open(undefined, 'OTHER');
    const saved = spyOn(form.saved, 'emit');
    form.form.patchValue({ emailAddress: 'a@x.test', billing: { ...billing, state: 'Goa' } });
    form.save();

    expect(customers.addCustomers).toHaveBeenCalledWith({
      emailAddress: 'a@x.test', language: 'fr', billing: { ...billing, zone: null, stateProvince: 'Goa' },
    }, 'OTHER');
    expect(saved).toHaveBeenCalledWith({ id: 8 });
  });

  it('adds the delivery address when asked to', () => {
    const form = open();
    form.addDelivery(true);
    expect(form.parts).toEqual(['billing', 'delivery']);
    form.addDelivery(false);
    expect(form.parts).toEqual(['billing']);
  });

  it('keeps both saved addresses when one field changes', () => {
    const form = open({
      id: 7, emailAddress: 'a@x.test', billing: { ...billing, zone: 'RJ' },
      delivery: { ...billing, address: '9 Hill Road', stateProvince: 'Goa' },
    });
    form.form.patchValue({ billing: { city: 'Pali' } });
    form.save();

    const [body, id] = customers.updateCustomers.calls.mostRecent().args;
    expect(id).toBe(7 as any);
    expect(body.billing).toEqual({ ...billing, city: 'Pali', zone: 'RJ', stateProvince: null });
    expect(body.delivery).toEqual({ ...billing, address: '9 Hill Road', zone: null, stateProvince: 'Goa' });
  });

  it('keeps what was typed when the API refuses', () => {
    customers.addCustomers.and.returnValue(throwError(() => ({ status: 409 })));
    const form = open();
    form.form.patchValue({ emailAddress: 'taken@x.test', billing });
    form.form.markAsDirty();
    form.save();

    expect(form.saving).toBeFalse();
    expect(form.form.dirty).toBeTrue();
  });
});
