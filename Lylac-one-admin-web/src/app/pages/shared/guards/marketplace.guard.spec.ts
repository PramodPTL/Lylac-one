import { TestBed } from '@angular/core/testing';
import { provideRouter, UrlTree } from '@angular/router';

import { signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { MarketplaceGuard } from './marketplace.guard';

describe('MarketplaceGuard', () => {
  beforeEach(() => TestBed.configureTestingModule({ providers: [provideRouter([])] }));
  afterEach(() => signOutTestAdmin());

  const activate = () => TestBed.inject(MarketplaceGuard).canActivate(null, null);

  it('lets an admin through', () => {
    signInTestAdmin({ isAdmin: true });
    expect(activate()).toBeTrue();
  });

  it('sends other roles to the dashboard', () => {
    signInTestAdmin({ isAdminOrder: true });
    expect(activate() instanceof UrlTree).toBeTrue();
  });
});
