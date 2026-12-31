import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, provideRouter, UrlTree } from '@angular/router';

import { signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { RoleGuard } from './role.guard';

describe('RoleGuard', () => {
  beforeEach(() => TestBed.configureTestingModule({ providers: [provideRouter([])] }));
  afterEach(() => signOutTestAdmin());

  const activate = (...roles: string[]) =>
    TestBed.inject(RoleGuard).canActivate({ data: { roles } } as unknown as ActivatedRouteSnapshot);

  it('lets the named role in', () => {
    signInTestAdmin({ isAdminOrder: true });
    expect(activate('isAdminOrder')).toBeTrue();
  });

  it('lets every kind of admin in', () => {
    for (const role of ['isSuperadmin', 'isAdmin', 'isAdminRetail']) {
      signInTestAdmin({ [role]: true });
      expect(activate('isAdminStore')).withContext(role).toBeTrue();
      signOutTestAdmin();
    }
  });

  it('sends other staff home', () => {
    signInTestAdmin({ isAdminCatalogue: true });
    expect(activate('isAdminOrder') instanceof UrlTree).toBeTrue();
  });

  it('keeps the other admins out of a route that is for one role only', () => {
    const only = () => TestBed.inject(RoleGuard)
      .canActivate({ data: { only: ['isSuperadmin'] } } as unknown as ActivatedRouteSnapshot);
    for (const role of ['isAdmin', 'isAdminRetail', 'isAdminStore']) {
      signInTestAdmin({ [role]: true });
      expect(only() instanceof UrlTree).withContext(role).toBeTrue();
    }
    signInTestAdmin({ isSuperadmin: true });
    expect(only()).toBeTrue();
  });
});
