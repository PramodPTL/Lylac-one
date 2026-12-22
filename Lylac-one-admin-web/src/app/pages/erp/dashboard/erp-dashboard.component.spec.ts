/* eslint-disable @typescript-eslint/naming-convention -- API paths and report columns */
import { BehaviorSubject, of } from 'rxjs';

import { ErpDashboardComponent } from './erp-dashboard.component';

describe('ErpDashboardComponent', () => {
  const now = new Date();
  const two = (n: number) => String(n).padStart(2, '0');
  const today = `${now.getFullYear()}-${two(now.getMonth() + 1)}-${two(now.getDate())}`;
  const answers: { [path: string]: any } = {
    '/dashboard': { widgets: [] },
    '/reports': [{ key: 'SALES_BY_DAY' }, { key: 'SALES_BY_PRODUCT' }],
    '/reports/SALES_BY_DAY': { rows: [{ day: today, net: 100, invoices: 1 }], totals: { net: 100 } },
    '/reports/SALES_BY_PRODUCT': {
      rows: [
        { name: 'Small', net_taxable: 10 },
        { name: 'Returned', net_taxable: -5 },
        { name: 'Big', net_taxable: 90 },
      ],
      totals: {},
    },
  };
  const erp: any = {
    context$: new BehaviorSubject({ activated: true }),
    can: () => true,
    hasFeature: () => true,
    get: (path: string) => of(answers[path]),
  };

  it('draws only the allowed reports, a column a day and the largest products first', () => {
    const screen = new ErpDashboardComponent(erp, null, { instant: (key: string) => key } as any);
    screen.ngOnInit();

    expect(screen.charts.map(c => c.report)).toEqual(['SALES_BY_DAY', 'SALES_BY_PRODUCT']);
    const [trend, products] = screen.charts;
    expect(trend.points.length).toBe(30);
    expect(trend.points[29].value).toBe(100);
    expect(trend.points[0].value).toBe(0);
    expect(products.points.map(p => p.label)).toEqual(['Big', 'Small']);

    screen.setDays(7);
    expect(trend.points.length).toBe(7);
    screen.ngOnDestroy();
  });
});
