import { TestBed } from '@angular/core/testing';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../testing/admin-testing';
import { OrdersService } from '../orders/services/orders.service';
import { CurrentStoreService } from '../shared/services/current-store.service';
import { UserService } from '../shared/services/user.service';
import { SharedUiModule } from '../shared/ui/shared-ui.module';
import { HomeComponent } from './home.component';

const order = (id: number, orderStatus: string) =>
  ({ id, orderStatus, currency: 'INR', total: { value: 96 }, billing: { firstName: 'Asha', lastName: 'Rao' } });
const STORE = {
  code: 'TEST_STORE', name: 'City Care', supportedLanguages: [{ code: 'en' }],
  address: { address: '7 Lake Road', city: 'Jodhpur', country: 'IN' },
};

const KEPT = ['merchantLanguage', 'merchantName', 'supportedLanguages', 'defaultCountry'];

describe('HomeComponent', () => {
  let orders: jasmine.SpyObj<OrdersService>;
  let toastr: jasmine.SpyObj<ToastrService>;

  const open = (roles: Record<string, boolean>, change: () => void = () => { }) => {
    signInTestAdmin(roles);
    orders = jasmine.createSpyObj('OrdersService', ['getOrders', 'getStatistics', 'addHistory']);
    orders.getOrders.and.callFake((query: any) => of({
      orders: query.status ? [order(query.status === 'ORDERED' ? 9 : 5, query.status)] : [order(9, 'ORDERED')],
    }));
    orders.getStatistics.and.returnValue(of({
      products: { listed: 48, outOfStock: 4 }, orders: { ordersByStatus: Object.fromEntries([['ORDERED', 3]]) },
    }));
    orders.addHistory.and.returnValue(of(null));
    toastr = jasmine.createSpyObj('ToastrService', ['success', 'warning']);
    change();
    TestBed.configureTestingModule(adminTestingModule(HomeComponent, {
      imports: [SharedUiModule],
      providers: [
        { provide: OrdersService, useValue: orders },
        { provide: ToastrService, useValue: toastr },
        { provide: UserService, useValue: { getUserProfile: () => of({ defaultLanguage: 'en' }) } },
        { provide: CurrentStoreService, useValue: { store$: of(STORE), liveUrl: () => 'https://shop.test/city-care' } },
      ],
    }));
    const fixture = TestBed.createComponent(HomeComponent);
    fixture.detectChanges();
    return { page: fixture.componentInstance, el: fixture.nativeElement as HTMLElement };
  };

  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
    KEPT.forEach(key => localStorage.removeItem(key));
  });

  it('shows the counts, each opening its list, and new orders before those being prepared', () => {
    const { page, el } = open({ isAdmin: true });
    const cards = [...el.querySelectorAll('ngx-stat-card')];
    expect(cards.map(card => card.querySelector('.ly-stat-value').textContent)).toEqual(['3', '0', '48', '4']);
    expect(cards[0].querySelector('a').getAttribute('href')).toBe('/pages/orders/order-list?status=ORDERED');
    expect(page.queue.rows.map(row => row.id)).toEqual([9, 5]);
    expect(el.textContent.toLowerCase()).not.toContain('revenue');
  });

  it('keeps for other screens what they read from the browser', () => {
    open({ isAdmin: true });
    expect(KEPT.map(key => localStorage.getItem(key)))
      .toEqual(['en', 'City Care', '[{"code":"en"}]', 'IN']);
  });

  it('keeps no pharmacy for the platform admin, who works in none', () => {
    open({ isSuperadmin: true });
    expect(KEPT.map(key => localStorage.getItem(key))).toEqual([null, null, null, null]);
  });

  it('asks for no orders and shows no order cards to staff who may not read them', () => {
    const { el } = open({ isAdminCatalogue: true });
    expect(orders.getOrders).not.toHaveBeenCalled();
    expect(orders.getStatistics).not.toHaveBeenCalled();
    expect(el.querySelector('ngx-stat-card')).toBeNull();
    expect(el.textContent).toContain('7 Lake Road, Jodhpur');
  });

  it('shows the platform admin all pharmacies instead of one store\'s orders', () => {
    const { el } = open({ isSuperadmin: true });
    expect(orders.getOrders).not.toHaveBeenCalled();
    expect(el.querySelector('ngx-platform-overview')).toBeTruthy();
    expect(el.querySelector('ngx-data-table')).toBeNull();
  });

  it('gives order staff no link to the products they may not open', () => {
    const { el } = open({ isAdminOrder: true });
    expect([...el.querySelectorAll('ngx-stat-card a')].length).toBe(2);
  });

  it('keeps the other parts when one fails', () => {
    const { page, el } = open({ isAdmin: true },
      () => orders.getStatistics.and.returnValue(throwError(() => ({ status: 500 }))));
    expect(el.querySelector('.ly-stat-value').textContent).toBe('–');
    expect(page.queue.rows.length).toBe(2);

    orders.getOrders.and.returnValue(throwError(() => ({ status: 500 })));
    page.loadRecent();
    expect([page.recent.failed, page.queue.failed]).toEqual([true, false]);
  });

  it('accepts a new order and reads everything again', () => {
    const { page } = open({ isAdmin: true });
    orders.getOrders.calls.reset();
    page.accept(order(9, 'ORDERED'));
    expect(orders.addHistory.calls.mostRecent().args.slice(0, 2))
      .toEqual([9, jasmine.objectContaining({ status: 'PROCESSED', comments: '' })]);
    expect(orders.getOrders).toHaveBeenCalledTimes(3);

    orders.addHistory.and.returnValue(throwError(() => ({ status: 409 })));
    page.accept(order(9, 'ORDERED'));
    expect(toastr.warning).toHaveBeenCalledTimes(1);
    expect(orders.getOrders).toHaveBeenCalledTimes(6);
  });
});
