import { signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { SecurityService } from './security.service';

describe('SecurityService', () => {
  const security = new SecurityService();
  const answers = () => [security.isSuperAdmin(), security.isRetailAdmin(), security.hasRetailAdminRole(),
    security.hasAdminRole(), security.isAnAdmin()];

  afterEach(() => signOutTestAdmin());

  it('gives nobody a role when none are kept or they cannot be read', () => {
    [null, 'null', '', 'not json'].forEach(roles => {
      localStorage.removeItem('roles');
      if (roles !== null) {
        localStorage.setItem('roles', roles);
      }
      expect(answers()).withContext(`${roles}`).toEqual([false, false, false, false, false]);
    });
  });

  it('reads the roles of who is signed in', () => {
    signInTestAdmin({ isSuperadmin: true });
    expect(answers()).toEqual([true, true, false, false, true]);
    signInTestAdmin({ isAdminRetail: true });
    expect(answers()).toEqual([false, true, true, false, true]);
    signInTestAdmin({ isAdmin: true });
    expect(answers()).toEqual([false, false, false, true, true]);
  });
});
