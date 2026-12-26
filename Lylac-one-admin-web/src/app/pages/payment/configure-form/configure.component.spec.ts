import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, Router } from '@angular/router';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { PaymentService } from '../services/payment.service';
import { ConfigureComponent } from './configure.component';

describe('ConfigureComponent', () => {
  let payment: jasmine.SpyObj<PaymentService>;

  const open = (id: string) => {
    signInTestAdmin({ isAdmin: true });
    TestBed.configureTestingModule(adminTestingModule(ConfigureComponent, {
      providers: [
        { provide: PaymentService, useValue: payment },
        { provide: ConfirmService, useValue: {} },
        { provide: ToastrService, useValue: jasmine.createSpyObj('ToastrService', ['success', 'error']) },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id }) } } },
      ],
    }));
    spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    const page = TestBed.createComponent(ConfigureComponent).componentInstance;
    page.ngOnInit();
    return page;
  };
  const sent = () => payment.savePayment.calls.mostRecent().args[0];

  beforeEach(() => {
    payment = jasmine.createSpyObj('PaymentService', {
      getPaymentModulesDetails: of({ active: true, defaultSelected: false, integrationKeys: {} }),
      savePayment: of(null),
    });
  });
  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('saves cash on delivery without keys', () => {
    const page = open('cod');
    page.form.patchValue({ defaultSelected: true });
    page.save();

    expect(sent()).toEqual({
      code: 'cod', active: true, defaultSelected: true, integrationKeys: {}, integrationOptions: null,
    });
  });

  it('keeps the saved keys, also the ones it has no field for', () => {
    payment.getPaymentModulesDetails.and.returnValue(of({
      active: true, defaultSelected: true,
      integrationKeys: { secretKey: 's', publishableKey: 'p', transaction: ['SALE'], other: 'x' },
    }));
    const page = open('stripe');
    page.save();

    expect(sent().integrationKeys).toEqual({ secretKey: 's', publishableKey: 'p', transaction: 'SALE', other: 'x' });
  });

  it('does not send a money order without an address, which the API refuses', () => {
    const page = open('moneyorder');
    page.save();

    expect(payment.savePayment).not.toHaveBeenCalled();
    expect(page.missing(page.fields[0])).toBeTrue();
  });

  it('has no form for a method that the store cannot use or this admin does not know', () => {
    payment.getPaymentModulesDetails.and.returnValue(throwError(() => ({ status: 404 })));
    const page = open('stripe');

    expect(page.notFound).toBeTrue();
    expect(page.form).toBeUndefined();
  });
});
