import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';

import { signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { SuperadminStoreRetailCatalogueGuard } from './superadmin-store-retail-catalogue.guard';

describe('SuperadminStoreRetailCatalogueGuard', () => {
  beforeEach(() => TestBed.configureTestingModule({ providers: [provideRouter([])] }));
  afterEach(() => signOutTestAdmin());

  const activate = () => {
    spyOn(TestBed.inject(Router), 'navigate');
    return TestBed.inject(SuperadminStoreRetailCatalogueGuard).canActivate(null, null);
  };

  it('lets a store admin (ADMIN group) open Catalogue', () => {
    signInTestAdmin({ isAdmin: true });
    expect(activate()).toBeTrue();
  });

  it('still lets catalogue, retailer, store and platform admins in', () => {
    for (const role of ['isAdminCatalogue', 'isAdminRetail', 'isAdminStore', 'isSuperadmin']) {
      signInTestAdmin({ [role]: true });
      expect(TestBed.inject(SuperadminStoreRetailCatalogueGuard).canActivate(null, null)).withContext(role).toBeTrue();
      signOutTestAdmin();
    }
  });

  it('sends an orders-only admin home', () => {
    signInTestAdmin({ isAdminOrder: true });
    expect(activate()).toBeFalse();
    expect(TestBed.inject(Router).navigate).toHaveBeenCalledWith(['home']);
  });
});
