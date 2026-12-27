import { ChangeDetectorRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, RouterModule } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { SharedUiModule } from '../../shared/ui/shared-ui.module';
import { CustomersRoutingModule } from '../customer-routing.module';
import { CustomersService } from '../services/customer.service';
import { CustomerListComponent } from './customer-list.component';

describe('CustomerListComponent', () => {
  let customers: jasmine.SpyObj<CustomersService>;

  const open = async (url: string, roles: Record<string, boolean> = { isAdmin: true }) => {
    signInTestAdmin(roles);
    TestBed.configureTestingModule(adminTestingModule(CustomerListComponent, {
      imports: [SharedUiModule, RouterModule],
      providers: [
        provideRouter([{ path: 'list', component: CustomerListComponent }]),
        { provide: CustomersService, useValue: customers },
      ],
    }));
    const harness = await RouterTestingHarness.create();
    const list = await harness.navigateByUrl(url, CustomerListComponent);
    const render = () => {
      harness.routeDebugElement.injector.get(ChangeDetectorRef).markForCheck();
      harness.detectChanges();
    };
    return { harness, list, render, page: harness.routeNativeElement };
  };
  const asked = () => customers.getCustomers.calls.mostRecent().args[0];

  beforeEach(() => {
    customers = jasmine.createSpyObj('CustomersService', {
      getCustomers: of({ recordsTotal: 45, totalPages: 3, customers: [{
        id: 7, firstName: 'Asha', lastName: 'Rao', emailAddress: 'a@x.test', billing: { phone: '98', city: 'Jodhpur' },
      }] }),
    });
  });
  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('asks the API for the page of the address, counted from 0 (ADR 0050)', async () => {
    await open('/list?page=3');

    expect(asked()).toEqual({ store: 'TEST_STORE', page: '2', count: '20' });
  });

  it('sends the search, the sort and the page size of the address', async () => {
    await open('/list?q=asha&sort=email&dir=desc&size=50');

    expect(asked())
      .toEqual({ store: 'TEST_STORE', page: '0', count: '50', sort: 'email', direction: 'desc', q: 'asha' });
  });

  it('ignores a sort the screen does not offer', async () => {
    await open('/list?sort=password');

    expect(asked().sort).toBeUndefined();
  });

  it('links each customer to the profile and offers a search', async () => {
    const { page } = await open('/list');

    expect(page.querySelector('td a').getAttribute('href')).toBe('/pages/customer/7');
    expect(page.textContent).toContain('Jodhpur');
    expect(page.querySelector('ngx-filter-bar input[type=search]')).not.toBeNull();
  });

  it('shows a store owner their own store only, whatever the address says', async () => {
    const { page } = await open('/list?store=OTHER');

    expect(asked().store).toBe('TEST_STORE');
    expect(page.querySelector('ngx-store-autocomplete')).toBeNull();
  });

  it('lets a platform admin choose the store and keeps it in the links', async () => {
    const { page } = await open('/list?store=OTHER', { isSuperadmin: true });

    expect(asked().store).toBe('OTHER');
    expect(page.querySelector('td a').getAttribute('href')).toBe('/pages/customer/7?store=OTHER');
  });

  it('offers to try again after a failure', async () => {
    customers.getCustomers.and.returnValue(throwError(() => new Error('down')));
    const { list, render, page } = await open('/list');
    expect(list.failed).toBeTrue();

    customers.getCustomers.and.returnValue(of({ customers: [], recordsTotal: 0, totalPages: 0 }));
    list.reload();
    render();
    expect(list.failed).toBeFalse();
    expect(page.textContent).toContain('CUSTOMERS.NONE');
  });

  it('sends the old set-password address to the list', async () => {
    signInTestAdmin();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: 'customer', loadChildren: () => CustomersRoutingModule }]),
        { provide: CustomersService, useValue: customers },
      ],
    });
    const router = TestBed.inject(Router);
    await router.navigateByUrl('/customer/set-credentials');
    expect(router.url).toBe('/customer/list');
  });
});
