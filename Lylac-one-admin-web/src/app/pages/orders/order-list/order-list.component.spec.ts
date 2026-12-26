import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { CustomersService } from '../../customers/services/customer.service';
import { ListComponent } from '../../customers/customer/list.component';
import { OrdersService } from '../services/orders.service';
import { OrderListComponent } from './order-list.component';

describe('list paging', () => {
  beforeEach(() => signInTestAdmin());
  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('asks the orders API for page 0 first (it pages from 0)', () => {
    const orders = jasmine.createSpyObj('OrdersService', { getOrders: of({ orders: [], recordsTotal: 0 }) });
    TestBed.configureTestingModule(adminTestingModule(OrderListComponent, {
      providers: [{ provide: OrdersService, useValue: orders }],
    }));
    const component = TestBed.createComponent(OrderListComponent).componentInstance;

    component.getOrderList();
    expect(orders.getOrders.calls.mostRecent().args[0].page).toBe(0);
    component.changePage({ action: 'onNext' });
    expect(orders.getOrders.calls.mostRecent().args[0].page).toBe(1);
  });

  it('lists the orders the API returns and opens one', () => {
    const orders = jasmine.createSpyObj('OrdersService', {
      getOrders: of({ orders: [{ id: 42, billing: {}, total: { value: 10 } }], recordsTotal: 1 }),
    });
    TestBed.configureTestingModule(adminTestingModule(OrderListComponent, {
      providers: [{ provide: OrdersService, useValue: orders }],
    }));
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    const component = TestBed.createComponent(OrderListComponent).componentInstance;

    component.getOrderList();
    expect(orders.getOrders.calls.mostRecent().args[0].store).toBe('TEST_STORE');
    expect(component.totalCount).toBe(1);
    expect(component.loadingList).toBeFalse();
    component.route({ data: { id: 42 } });
    expect(navigate).toHaveBeenCalledWith(['pages/orders/order-details']);
  });

  it('asks the customers API for a row offset (its `page` is the first row)', () => {
    const customers = jasmine.createSpyObj('CustomersService', { getCustomers: of({ customers: [], totalPages: 0 }) });
    TestBed.configureTestingModule(adminTestingModule(ListComponent, {
      providers: [{ provide: CustomersService, useValue: customers }],
    }));
    const component = TestBed.createComponent(ListComponent).componentInstance;

    component.getCustomers();
    expect(customers.getCustomers.calls.mostRecent().args[0].page).toBe(0);
    component.changePage({ action: 'onNext' });
    expect(customers.getCustomers.calls.mostRecent().args[0].page).toBe(component.perPage);
  });
});
