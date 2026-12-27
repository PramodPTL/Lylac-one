import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, Router, RouterModule } from '@angular/router';
import { NbEvaIconsModule } from '@nebular/eva-icons';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { OrdersService } from '../../orders/services/orders.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { SharedUiModule } from '../../shared/ui/shared-ui.module';
import { CustomersService } from '../services/customer.service';
import { CustomerDetailsComponent } from './customer-details.component';

describe('CustomerDetailsComponent', () => {
  let customers: jasmine.SpyObj<CustomersService>;
  let orders: jasmine.SpyObj<OrdersService>;
  let confirm: jasmine.SpyObj<ConfirmService>;
  let fixture: ComponentFixture<CustomerDetailsComponent>;

  const order = (id: number, email: string) =>
    ({ id, billing: { email }, total: { value: 100 }, currency: 'INR', orderStatus: 'ORDERED' });
  const open = (roles: Record<string, boolean> = { isAdmin: true }, store?: string) => {
    signInTestAdmin(roles);
    TestBed.configureTestingModule(adminTestingModule(CustomerDetailsComponent, {
      imports: [SharedUiModule, RouterModule, NbEvaIconsModule],
      providers: [
        { provide: CustomersService, useValue: customers },
        { provide: OrdersService, useValue: orders },
        { provide: ConfirmService, useValue: confirm },
        { provide: ToastrService, useValue: jasmine.createSpyObj('ToastrService', ['success', 'error']) },
        { provide: ActivatedRoute, useValue: { snapshot: {
          paramMap: convertToParamMap({ id: '7' }), queryParamMap: convertToParamMap(store ? { store } : {}),
        } } },
      ],
    }));
    fixture = TestBed.createComponent(CustomerDetailsComponent);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  };

  beforeEach(() => {
    customers = jasmine.createSpyObj('CustomersService', {
      getCustomerDetails: of({
        id: 7, firstName: 'Asha', lastName: 'Rao', emailAddress: 'asha@x.test', userName: 'asha@x.test',
        billing: {
          phone: '9812345670', address: '4 Lake Road', city: 'Jodhpur', zone: 'RJ', country: 'IN', postalCode: '342001',
        },
      }),
      getZones: of([{ code: 'RJ', name: 'Rajasthan' }]),
      deleteCustomer: of(null),
    });
    orders = jasmine.createSpyObj('OrdersService', {
      getOrders: of({ recordsTotal: 2, orders: [order(12, 'asha@x.test'), order(13, 'natasha@x.test')] }),
    });
    confirm = jasmine.createSpyObj('ConfirmService', { ask: of(true) });
  });
  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('shows the address with its state, and the phone as a link to call', () => {
    const page = open();

    expect(page.textContent).toContain('Jodhpur, Rajasthan, 342001');
    expect(page.querySelector('a[href="tel:9812345670"]')).not.toBeNull();
  });

  it('lists this customer’s orders only, though the API matches a part of the email', () => {
    const page = open();

    expect(orders.getOrders).toHaveBeenCalledWith({ email: 'asha@x.test', count: 10, page: 0 });
    expect(page.querySelector('tbody a').getAttribute('href')).toBe('/pages/orders/order-details/12');
    expect(page.textContent).not.toContain('#13');
  });

  it('offers a store owner no change, because the API refuses it', () => {
    const page = open({ isAdmin: true }, 'OTHER');

    expect(page.querySelectorAll('button[nbButton]').length).toBe(0);
    // and the store in the address is not theirs to choose
    expect(customers.getCustomerDetails).toHaveBeenCalledWith('7', undefined);
  });

  it('deletes after a platform admin confirms, in the store that was open', () => {
    open({ isSuperadmin: true }, 'OTHER');
    const go = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);

    confirm.ask.and.returnValue(of(false));
    fixture.componentInstance.remove();
    expect(customers.deleteCustomer).not.toHaveBeenCalled();

    confirm.ask.and.returnValue(of(true));
    fixture.componentInstance.remove();
    expect(customers.deleteCustomer).toHaveBeenCalledWith('7', 'OTHER');
    expect(go).toHaveBeenCalledWith(['/pages/customer/list'], { queryParams: { store: 'OTHER' } });
  });

  it('says so when the customer never used this store', () => {
    customers.getCustomerDetails.and.returnValue(throwError(() => ({ status: 404 })));
    const page = open();

    expect(page.textContent).toContain('CUSTOMERS.NOT_FOUND');
    expect(orders.getOrders).not.toHaveBeenCalled();
  });

  it('keeps the profile when only the orders fail', () => {
    orders.getOrders.and.returnValue(throwError(() => ({ status: 500 })));
    const page = open();

    expect(page.textContent).toContain('4 Lake Road');
    expect(fixture.componentInstance.ordersFailed).toBeTrue();
  });
});
