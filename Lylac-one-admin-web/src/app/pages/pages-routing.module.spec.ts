import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, provideRouter, Routes, ROUTES, UrlTree } from '@angular/router';

import { signInTestAdmin, signOutTestAdmin } from '../../testing/admin-testing';
import { PagesRoutingModule } from './pages-routing.module';
import { RoleGuard } from './shared/guards/role.guard';

describe('admin routes', () => {
  afterEach(() => signOutTestAdmin());

  it('open the catalogue to those who may write there (ADR 0040), so not to store admins', () => {
    TestBed.configureTestingModule({ imports: [PagesRoutingModule], providers: [provideRouter([])] });
    const routes: Routes = TestBed.inject(ROUTES).flat();
    const catalogue = routes.find(route => !!route.children).children.find(route => route.path === 'catalogue');
    expect(catalogue.canActivate).toEqual([RoleGuard]);

    const opens = (role: string) => {
      signInTestAdmin({ [role]: true });
      return TestBed.inject(RoleGuard).canActivate({ data: catalogue.data } as ActivatedRouteSnapshot);
    };
    for (const role of ['isSuperadmin', 'isAdmin', 'isAdminRetail', 'isAdminCatalogue']) {
      expect(opens(role)).withContext(role).toBeTrue();
    }
    for (const role of ['isAdminStore', 'isAdminOrder', 'isAdminContent']) {
      expect(opens(role) instanceof UrlTree).withContext(role).toBeTrue();
    }
  });
});
