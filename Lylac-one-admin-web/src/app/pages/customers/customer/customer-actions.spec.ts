import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { CustomersRoutingModule } from '../customer-routing.module';
import { CustomersService } from '../services/customer.service';
import { AddComponent } from './add.component';
import { ListComponent } from './list.component';

/** Only platform admins may change or delete an account (ADR 0017, CustomerApi.requirePlatformAdmin). */
describe('customer actions', () => {
  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
    localStorage.removeItem('customerid');
  });

  const listAs = (roles: Record<string, boolean>): ListComponent => {
    signInTestAdmin(roles);
    const customers = jasmine.createSpyObj('CustomersService', { getCustomers: of({ customers: [], totalPages: 0 }) });
    TestBed.configureTestingModule(adminTestingModule(ListComponent, {
      providers: [{ provide: CustomersService, useValue: customers }],
    }));
    const component = TestBed.createComponent(ListComponent).componentInstance;
    component.setSettings();
    return component;
  };

  const addAs = (roles: Record<string, boolean>): AddComponent => {
    signInTestAdmin(roles);
    TestBed.configureTestingModule(adminTestingModule(AddComponent));
    return TestBed.createComponent(AddComponent).componentInstance;
  };

  it('offers a platform admin edit and delete', () => {
    const actions = (listAs({ isSuperadmin: true }).settings as any).actions;
    expect(actions.custom.map((action: any) => action.name)).toEqual(['edit', 'delete']);
  });

  it('offers a store owner neither, because the API refuses both', () => {
    expect((listAs({ isAdmin: true }).settings as any).actions).toBeFalsy();
  });

  it('lets a store owner add a customer but not save an existing one', () => {
    const component = addAs({ isAdmin: true });
    expect(component.canSave).toBeTrue();
    component.customerID = '12';
    expect(component.canSave).toBeFalse();
  });

  it('sends the old set-password address to the list', async () => {
    signInTestAdmin();
    TestBed.configureTestingModule({
      providers: [provideRouter([{ path: 'customer', loadChildren: () => CustomersRoutingModule }])],
    });
    const router = TestBed.inject(Router);
    await router.navigateByUrl('/customer/set-credentials');
    expect(router.url).toBe('/customer/list');
  });
});
