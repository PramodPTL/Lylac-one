import { signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { StorageService } from './storage.service';

describe('StorageService', () => {
  const storage = new StorageService();
  const kept = () => [storage.getUserId(), storage.getMerchant(), storage.getUserRoles()];

  afterEach(() => signOutTestAdmin());

  it('gives what was kept at sign-in, and nothing when there is nothing', () => {
    signOutTestAdmin();
    expect(kept()).toEqual([null, null, {}]);
    signInTestAdmin({ isAdmin: true });
    expect(kept()).toEqual(['1', 'TEST_STORE', { isAdmin: true }]);
  });
});
