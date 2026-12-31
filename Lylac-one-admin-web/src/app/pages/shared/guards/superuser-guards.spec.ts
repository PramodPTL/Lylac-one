import { Type } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, UrlTree } from '@angular/router';

import { signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { UserService } from '../services/user.service';
import { MarketplaceGuard } from './marketplace.guard';
import { StoreGuard } from './store.guard';
import { SuperuserAdminRetailStoreGuard } from './superuser-admin-retail-store.guard';
import { SuperuserAdminRetailGuard } from './superuser-admin-retail.guard';
import { SuperuserAdminGuard } from './superuser-admin.guard';

interface Guard {
  canActivate(route: any, state: any): boolean | UrlTree;
}

const GUARDS: Type<Guard>[] = [MarketplaceGuard, StoreGuard, SuperuserAdminRetailStoreGuard,
  SuperuserAdminRetailGuard, SuperuserAdminGuard];

describe('the older role guards', () => {
  beforeEach(() => TestBed.configureTestingModule({
    providers: [provideRouter([]), { provide: UserService, useValue: { roles: {} } }],
  }));
  afterEach(() => signOutTestAdmin());

  GUARDS.forEach(guard => {
    const asked = () => TestBed.inject(guard).canActivate(null, null);
    const home = (answer: boolean | UrlTree) => TestBed.inject(Router).serializeUrl(answer as UrlTree);

    it(`${guard.name} sends other staff to the dashboard`, () => {
      signInTestAdmin({ isAdminOrder: true });
      expect(home(asked())).toBe('/pages/home');
    });

    it(`${guard.name} does not fail without readable roles`, () => {
      [null, 'null', 'not json'].forEach(roles => {
        localStorage.removeItem('roles');
        if (roles !== null) {
          localStorage.setItem('roles', roles);
        }
        expect(home(asked())).withContext(`${roles}`).toBe('/pages/home');
      });
    });
  });

  it('let the platform admin in', () => {
    signInTestAdmin();
    GUARDS.filter(guard => guard !== StoreGuard).forEach(guard =>
      expect(TestBed.inject(guard).canActivate(null, null)).withContext(guard.name).toBeTrue());
  });
});
