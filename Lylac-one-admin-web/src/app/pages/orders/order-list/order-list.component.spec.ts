import { ChangeDetectorRef } from '@angular/core';
import { fakeAsync, TestBed, tick } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of, Subject, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { CustomersService } from '../../customers/services/customer.service';
import { ListComponent } from '../../customers/customer/list.component';
import { SharedUiModule } from '../../shared/ui/shared-ui.module';
import { OrdersService } from '../services/orders.service';
import { OrderListComponent } from './order-list.component';

describe('OrderListComponent', () => {
  let orders: jasmine.SpyObj<OrdersService>;

  const open = async (url: string, roles: Record<string, boolean> = { isAdmin: true }) => {
    signInTestAdmin(roles);
    orders = jasmine.createSpyObj('OrdersService', {
      getOrders: of({ recordsTotal: 41, orders: [{
        id: 42, billing: { firstName: 'Asha', lastName: 'Rao', phone: '98' }, total: { value: 420 }, currency: 'INR',
        orderStatus: 'ORDERED', datePurchased: '2026-12-25T18:30:00.000+00:00',
      }] }),
      getStatistics: of({ orders: { ordersByStatus: Object.fromEntries([['ORDERED', 3], ['DELIVERED', 2]]) } }),
    });
    TestBed.configureTestingModule(adminTestingModule(OrderListComponent, {
      imports: [SharedUiModule],
      providers: [
        provideRouter([{ path: 'list', component: OrderListComponent }]),
        { provide: OrdersService, useValue: orders },
      ],
    }));
    const harness = await RouterTestingHarness.create();
    const list = await harness.navigateByUrl(url, OrderListComponent);
    const render = () => {
      harness.routeDebugElement.injector.get(ChangeDetectorRef).markForCheck();
      harness.detectChanges();
    };
    return { harness, list, render, page: harness.routeNativeElement };
  };
  const asked = () => orders.getOrders.calls.mostRecent().args[0];

  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('reads tab, search and page from the address (the API pages from 0)', async () => {
    const { page } = await open('/list?status=ORDERED&q=asha&page=2');

    expect(asked()).toEqual({ store: 'TEST_STORE', count: 20, page: 1, status: 'ORDERED', name: 'Asha' });
    expect(page.querySelector('.ly-active').textContent).toContain('ORDER_STATUS.ORDERED');
  });

  it('shows the count of every tab and a row that links to the order', async () => {
    const { page } = await open('/list');

    const counts = [...page.querySelectorAll('.ly-count')].map(c => c.textContent);
    expect(counts).toEqual(['5', '3', '0', '0', '0', '2', '0', '0']);
    expect(page.querySelector('td a').getAttribute('href')).toBe('/pages/orders/order-details/42');
    expect(page.textContent).toContain('Asha Rao');
    expect(page.textContent).toContain('₹420.00');
  });

  it('starts a new search at page 1 and keeps the tab', async () => {
    const { list, harness } = await open('/list?status=ORDERED&page=3');

    list.show({ q: '9812345673' });
    await harness.fixture.whenStable();
    expect(TestBed.inject(Router).url).toBe('/list?status=ORDERED&q=9812345673');
    expect(asked()).toEqual({ store: 'TEST_STORE', count: 20, page: 0, status: 'ORDERED', phone: '9812345673' });
  });

  it('ignores a store in the address unless it is the platform admin', async () => {
    await open('/list?store=OTHER');
    expect(asked().store).toBe('TEST_STORE');
    expect(orders.getStatistics).toHaveBeenCalledOnceWith('TEST_STORE');
  });

  it('lists the store the platform admin chose', async () => {
    const { page } = await open('/list?store=OTHER', { isSuperadmin: true });
    expect(asked().store).toBe('OTHER');
    expect(page.querySelector('td a').getAttribute('href')).toBe('/pages/orders/order-details/42?store=OTHER');
  });

  it('offers to try again after a failure, and still follows the next tab', async () => {
    const { list, harness, page, render } = await open('/list');
    orders.getOrders.and.returnValue(throwError(() => new Error('down')));
    list.show({ status: 'DELIVERED' });
    await harness.fixture.whenStable();
    render();
    expect(page.querySelector('ngx-error-state')).not.toBeNull();

    orders.getOrders.and.returnValue(of({ orders: [], recordsTotal: 0 }));
    list.reload();
    render();
    expect(page.querySelector('ngx-error-state')).toBeNull();
    expect(page.textContent).toContain('ORDERS.NONE_IN_STATUS');
  });

  it('drops a late answer of the tab that was left', async () => {
    const { list, harness } = await open('/list');
    const late = new Subject<any>();
    orders.getOrders.and.returnValue(late);
    list.show({ status: 'ORDERED' });
    await harness.fixture.whenStable();
    orders.getOrders.and.returnValue(of({ orders: [], recordsTotal: 0 }));
    list.show({ status: 'DELIVERED' });
    await harness.fixture.whenStable();

    late.next({ orders: [{ id: 1 }], recordsTotal: 1 });
    expect(list.orders).toEqual([]);
  });
});

describe('customer list paging', () => {
  beforeEach(() => signInTestAdmin());
  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('asks the customers API for a row offset (its `page` is the first row)', fakeAsync(() => {
    const customers = jasmine.createSpyObj('CustomersService', { getCustomers: of({ customers: [], totalPages: 0 }) });
    TestBed.configureTestingModule(adminTestingModule(ListComponent, {
      providers: [{ provide: CustomersService, useValue: customers }],
    }));
    const component = TestBed.createComponent(ListComponent).componentInstance;

    component.getCustomers();
    expect(customers.getCustomers.calls.mostRecent().args[0].page).toBe(0);
    component.changePage({ action: 'onNext' });
    expect(customers.getCustomers.calls.mostRecent().args[0].page).toBe(component.perPage);
    tick();
  }));
});
