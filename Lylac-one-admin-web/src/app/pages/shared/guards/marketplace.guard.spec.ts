import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';

import { signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { MarketplaceGuard } from './marketplace.guard';

describe('MarketplaceGuard', () => {
  beforeEach(() => TestBed.configureTestingModule({ providers: [provideRouter([])] }));
  afterEach(() => signOutTestAdmin());

  const activate = () => {
    spyOn(TestBed.inject(Router), 'navigate');
    return TestBed.inject(MarketplaceGuard).canActivate(null, null);
  };

  it('lets an admin through', () => {
    signInTestAdmin({ isAdmin: true });
    expect(activate()).toBeTrue();
  });

  it('returns false, not nothing, for other roles', () => {
    signInTestAdmin({ isAdminOrder: true });
    expect(activate()).toBeFalse();
  });
});
