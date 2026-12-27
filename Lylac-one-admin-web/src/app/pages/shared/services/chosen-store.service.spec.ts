import { convertToParamMap } from '@angular/router';

import { signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { ChosenStoreService } from './chosen-store.service';

describe('ChosenStoreService', () => {
  const service = new ChosenStoreService();
  const address = (store?: string) => convertToParamMap(store ? { store } : {});

  beforeEach(() => signInTestAdmin());

  afterEach(() => {
    service.forget();
    signOutTestAdmin();
  });

  it('remembers the platform admin\'s choice for the next list', () => {
    expect(service.of(address())).toBe('TEST_STORE');
    expect(service.of(address('citycare'))).toBe('citycare');
    expect(service.of(address())).toBe('citycare');
  });

  it('keeps everybody else in their own store', () => {
    service.of(address('citycare'));
    signInTestAdmin({ isAdmin: true });
    expect(service.of(address('citycare'))).toBe('TEST_STORE');
    expect(service.of(address())).toBe('TEST_STORE');
  });

  it('forgets a store that was deleted, not another one', () => {
    service.of(address('citycare'));
    service.forget('greenleaf');
    expect(service.of(address())).toBe('citycare');
    service.forget('citycare');
    expect(service.of(address())).toBe('TEST_STORE');
  });
});
