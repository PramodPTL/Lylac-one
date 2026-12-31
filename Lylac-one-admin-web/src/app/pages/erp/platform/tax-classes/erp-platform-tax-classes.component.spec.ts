import { of, throwError } from 'rxjs';

import { ErpPlatformTaxClassesComponent } from './erp-platform-tax-classes.component';
import { localDay } from '../../shared/local-day';

describe('ErpPlatformTaxClassesComponent', () => {
  let screen: ErpPlatformTaxClassesComponent;
  let post: jasmine.Spy;
  let errors: string[];

  beforeEach(() => {
    errors = [];
    post = jasmine.createSpy('post').and.returnValue(of({}));
    screen = new ErpPlatformTaxClassesComponent(
      { getQuietly: () => of([{ id: 3, code: 'MED', name: 'Medicine', rates: [] }]), postQuietly: post } as any,
      { success: () => null, error: (m: string) => errors.push(m) } as any, { instant: (k: string) => k } as any);
    screen.canManage = true;
    screen.ngOnInit();
  });

  it('lists the classes', () => {
    expect(screen.classes.length).toBe(1);
  });

  it('sends a nil or exempt rate as 0', () => {
    screen.openRate(3);
    screen.rate.category = 'NIL';
    screen.rate.rate = 5;
    screen.addRate();
    expect(post.calls.mostRecent().args[0]).toBe('/platform/tax-classes/3/rates');
    expect(post.calls.mostRecent().args[1]).toEqual(jasmine.objectContaining({ rate: 0, category: 'NIL' }));
  });

  it('tells a future rate, which can be corrected, from one in force, which can only be ended', () => {
    expect(screen.future({ effectiveFrom: '2999-01-01' })).toBeTrue();
    expect(screen.future({ effectiveFrom: localDay() })).toBeFalse();
    expect(screen.open({ effectiveFrom: '2017-07-01', effectiveTo: null })).toBeTrue();
    expect(screen.open({ effectiveFrom: '2017-07-01', effectiveTo: '2025-09-21' })).toBeFalse();
  });

  it('shows why a rate was refused', () => {
    post.and.returnValue(throwError(() => ({ error: { message: 'add rates in date order' } })));
    screen.openRate(3);
    screen.addRate();
    expect(errors).toEqual(['add rates in date order']);
  });
});
