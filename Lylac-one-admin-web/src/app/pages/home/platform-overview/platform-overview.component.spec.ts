/* eslint-disable @typescript-eslint/naming-convention -- API columns */
import { of, throwError } from 'rxjs';

import { PlatformOverviewComponent } from './platform-overview.component';

describe('PlatformOverviewComponent', () => {
  const daysAgo = (n: number) => new Date(Date.now() - n * 24 * 60 * 60 * 1000).toISOString();
  const store = (o: any) => ({ branch: false, open_for_orders: true, erp_active: true, license_state: 'VALID', ...o });
  const screenFor = (answer: any) => {
    const screen = new PlatformOverviewComponent({ get: () => answer } as any, { instant: (k: string) => k } as any);
    screen.ngOnInit();
    return screen;
  };

  it('counts pharmacies without branches, but checks the licence of every branch', () => {
    const screen = screenFor(of({
      ordersToday: 4,
      licenseAlertDays: 60,
      stores: [
        store({ store_id: 2, branch: true, license_state: 'EXPIRED', last_sign_in: daysAgo(9) }),
        store({ store_id: 1, last_sign_in: daysAgo(9) }),
        store({ store_id: 3, last_sign_in: daysAgo(1), open_for_orders: false, license_state: 'MISSING' }),
        store({ store_id: 4, erp_active: false }),
      ],
    }));

    expect(screen.ordersToday).toBe(4);
    expect(screen.pharmacies.length).toBe(3);
    expect(screen.open).toBe(2);
    expect(screen.erpActive).toBe(2);
    expect(screen.licences.map(s => s.store_id)).toEqual([2, 3]);
    expect(screen.quiet.map(s => s.store_id)).toEqual([1, 4]);
    expect(screen.quiet[1].lastSignIn).toBe('ERP.OVERVIEW.NEVER');
  });

  it('says so when the overview cannot be loaded, and loads it again when asked', () => {
    let answer: any = throwError(() => new Error('down'));
    const screen = new PlatformOverviewComponent({ get: () => answer } as any, { instant: (k: string) => k } as any);
    screen.ngOnInit();
    expect(screen.failed).toBeTrue();
    expect(screen.loading).toBeFalse();
    answer = of({ ordersToday: 1, stores: [] });
    screen.load();
    expect(screen.failed).toBeFalse();
    expect(screen.ordersToday).toBe(1);
  });
});
