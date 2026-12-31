import { of } from 'rxjs';

import { signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { CurrentStoreService } from './current-store.service';

describe('CurrentStoreService', () => {
  afterEach(() => signOutTestAdmin());

  it('reads the store once, and anew after signing out', () => {
    signInTestAdmin();
    let name = 'Old name';
    const getMerchant = jasmine.createSpy('getMerchant').and.callFake(() => of({ name }));
    const service = new CurrentStoreService({ getMerchant } as any);
    const shown = () => {
      const seen: string[] = [];
      service.store$.subscribe(store => seen.push(store.name)).unsubscribe();
      return seen;
    };
    expect([shown(), shown()]).toEqual([['Old name'], ['Old name']]);
    expect(getMerchant).toHaveBeenCalledTimes(1);

    service.reset();
    name = 'New name';
    expect(shown()).toEqual(['New name']);
    expect(getMerchant).toHaveBeenCalledTimes(2);
  });
});
