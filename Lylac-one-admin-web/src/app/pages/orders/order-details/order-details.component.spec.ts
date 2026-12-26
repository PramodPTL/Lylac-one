import { ChangeDetectorRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { NbEvaIconsModule } from '@nebular/eva-icons';
import { NbDialogService } from '@nebular/theme';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { SharedUiModule } from '../../shared/ui/shared-ui.module';
import { OrdersService } from '../services/orders.service';
import { OrderDetailsComponent } from './order-details.component';

const ORDER = {
  id: 42, orderStatus: 'ORDERED', nextStatuses: ['PROCESSED', 'CANCELED'], currency: 'INR', paymentType: 'COD',
  datePurchased: '2026-12-25T18:30:00.000+00:00',
  attributes: [{ key: 'deliveryMethod', value: 'PICKUP' }],
  billing: { firstName: 'Asha', lastName: 'Rao', phone: '9812345673', address: '7 Lake Road', city: 'Jodhpur' },
  customer: { emailAddress: 'asha@mail.test' },
  products: [{ productName: 'Dolo 650', sku: 'DOLO650', orderedQuantity: 3, price: '₹32.00', subTotal: '₹96.00',
    product: { manufacturer: { description: { name: 'Micro Labs' } } } }],
  totals: [{ module: 'subtotal', value: 96 }, { module: 'total', value: 96 }],
};

describe('OrderDetailsComponent', () => {
  let orders: jasmine.SpyObj<OrdersService>;

  const open = async (
    url: string, roles: Record<string, boolean> = { isAdminOrder: true }, details = of(ORDER as any),
  ) => {
    signInTestAdmin(roles);
    orders = jasmine.createSpyObj('OrdersService', {
      getOrderDetails: details,
      getHistory: of([{ id: 1, orderStatus: 'ORDERED', comments: null, date: 'Sat, 26 Dec 2026 20:37:41 +0530' }]),
      getTransactions: of([{ transactionType: 'AUTHORIZECAPTURE', amount: '₹96.00', transactionDate: '2026-12-26' }]),
      addHistory: of(null),
    });
    TestBed.configureTestingModule(adminTestingModule(OrderDetailsComponent, {
      imports: [SharedUiModule, NbEvaIconsModule],
      providers: [
        provideRouter([
          { path: 'pages/orders/order-details', component: OrderDetailsComponent },
          { path: 'pages/orders/order-details/:id', component: OrderDetailsComponent },
          { path: 'pages/orders/order-list', children: [] },
        ]),
        { provide: OrdersService, useValue: orders },
        { provide: ToastrService, useValue: jasmine.createSpyObj('ToastrService', ['success', 'warning']) },
      ],
    }));
    const harness = await RouterTestingHarness.create(url);
    await harness.fixture.whenStable();
    const page = harness.routeDebugElement?.componentInstance as OrderDetailsComponent;
    const render = () => {
      harness.routeDebugElement.injector.get(ChangeDetectorRef).markForCheck();
      harness.detectChanges();
      return harness.routeNativeElement;
    };
    return { harness, page, render };
  };

  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
    localStorage.removeItem('orderID');
  });

  it('shows what to pack, for whom and how it is paid', async () => {
    const { render } = await open('/pages/orders/order-details/42');
    const text = render().textContent;

    ['Dolo 650', 'Micro Labs · DOLO650', '× 3', '₹96.00', 'Asha Rao', 'ORDER_PAGE.PICKUP'].forEach(part =>
      expect(text).toContain(part));
    expect(render().querySelector('a[href^="tel:"]').getAttribute('href')).toBe('tel:9812345673');
    expect(orders.getOrderDetails).toHaveBeenCalledOnceWith('42', null);
  });

  it('opens an old address from the order kept in the browser', async () => {
    localStorage.setItem('orderID', '7');
    await open('/pages/orders/order-details');
    expect(TestBed.inject(Router).url).toBe('/pages/orders/order-details/7');
    expect(orders.getOrderDetails).toHaveBeenCalledOnceWith('7', null);
  });

  it('goes to the list when the old address has no order', async () => {
    await open('/pages/orders/order-details');
    expect(TestBed.inject(Router).url).toBe('/pages/orders/order-list');
    expect(orders.getOrderDetails).not.toHaveBeenCalled();
  });

  it('says "not found" for an order of another store, and offers a retry for other failures', async () => {
    let view = await open('/pages/orders/order-details/9', undefined, throwError(() => ({ status: 404 })));
    expect(view.render().textContent).toContain('ORDER_PAGE.NOT_FOUND');
    expect(orders.getTransactions).not.toHaveBeenCalled();
    TestBed.resetTestingModule();

    view = await open('/pages/orders/order-details/9', undefined, throwError(() => ({ status: 500 })));
    expect(view.render().querySelector('ngx-error-state')).not.toBeNull();
  });

  describe('steps', () => {
    const press = (el: HTMLElement, label: string) =>
      [...el.querySelectorAll('button')].find(button => button.textContent.trim() === label).click();
    const ask = (answer: boolean) => TestBed.inject(NbDialogService).open = jasmine.createSpy('open')
      .and.returnValue({ onClose: of(answer) });

    it('offers only what the API allows and accepts an order with one press', async () => {
      const { render, page } = await open('/pages/orders/order-details/42');
      expect(page.steps.map(step => step.status)).toEqual(['CANCELED', 'PROCESSED']);
      page.note = ' call first ';
      press(render(), 'ORDER_STEP.PROCESSED');

      const [id, body] = orders.addHistory.calls.mostRecent().args;
      expect([id, body.status, body.comments]).toEqual(['42', 'PROCESSED', 'call first']);
      expect(orders.getOrderDetails).toHaveBeenCalledTimes(2);
      expect(page.note).toBe('');
    });

    it('cancels only after a yes', async () => {
      const { render } = await open('/pages/orders/order-details/42');
      ask(false);
      press(render(), 'ORDER_STEP.CANCELED');
      expect(orders.addHistory).not.toHaveBeenCalled();
      ask(true);
      press(render(), 'ORDER_STEP.CANCELED');
      expect(orders.addHistory.calls.mostRecent().args[1].status).toBe('CANCELED');
    });

    it('shows the order as it is now when someone else moved it, and keeps the note', async () => {
      const { render, page } = await open('/pages/orders/order-details/42');
      orders.addHistory.and.returnValue(throwError(() => ({ status: 409 })));
      page.note = 'call first';
      press(render(), 'ORDER_STEP.PROCESSED');
      expect(orders.getOrderDetails).toHaveBeenCalledTimes(2);
      expect([page.note, page.moving]).toEqual(['call first', false]);
      expect(TestBed.inject(ToastrService).warning).toHaveBeenCalledOnceWith('ORDER_STEP.CHANGED');
    });
  });

  it('names another store only for the platform admin', async () => {
    await open('/pages/orders/order-details/42?store=OTHER', { isAdmin: true });
    expect(orders.getOrderDetails).toHaveBeenCalledOnceWith('42', null);
    TestBed.resetTestingModule();

    await open('/pages/orders/order-details/42?store=OTHER', { isSuperadmin: true });
    expect(orders.getOrderDetails).toHaveBeenCalledOnceWith('42', 'OTHER');
  });
});
