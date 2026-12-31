import { TestBed } from '@angular/core/testing';
import { RouterModule } from '@angular/router';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { SettingsComponent } from './settings.component';

describe('SettingsComponent', () => {
  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  const linksAs = (roles: Record<string, boolean>): string[] => {
    signInTestAdmin(roles);
    TestBed.configureTestingModule(adminTestingModule(SettingsComponent, { imports: [RouterModule] }));
    const fixture = TestBed.createComponent(SettingsComponent);
    fixture.detectChanges();
    return [...fixture.nativeElement.querySelectorAll('a')].map(a => a.getAttribute('href'));
  };

  it('leads a store owner to every setting of their own store', () => {
    expect(linksAs({ isAdmin: true })).toEqual([
      '/pages/store-management/store', '/pages/store-management/store-delivery/TEST_STORE',
      '/pages/store-management/store-stock/TEST_STORE', '/pages/store-management/store-directory/TEST_STORE',
      '/pages/payment/methods',
      '/pages/user-management/users', '/pages/user-management/profile',
    ]);
  });

  it('does not lead store staff to the users, stock counts and listing, which the API refuses them', () => {
    expect(linksAs({ isAdminStore: true })).toEqual([
      '/pages/store-management/store', '/pages/store-management/store-delivery/TEST_STORE', '/pages/payment/methods',
      '/pages/user-management/profile',
    ]);
  });
});
