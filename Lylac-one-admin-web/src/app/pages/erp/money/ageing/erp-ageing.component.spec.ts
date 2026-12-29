import { of, throwError } from 'rxjs';

import { ErpAgeingComponent } from './erp-ageing.component';

describe('ErpAgeingComponent', () => {
  const owed = (partyName: string, notDue: number, days1to30: number, over90: number) =>
    ({ partyName, notDue, days1to30, days31to60: 0, days61to90: 0, over90, total: notDue + days1to30 + over90 });
  let answers: Record<string, any>;
  let screen: ErpAgeingComponent;

  beforeEach(() => {
    answers = {};
    answers['CUSTOMER'] = of([owed('Not late', 900, 0, 0), owed('Late', 0.1, 0.2, 100)]);
    answers['SUPPLIER'] = of([owed('Agency', 52, 0, 0)]);
    screen = new ErpAgeingComponent({ getQuietly: (_path: string, p: any) => answers[p.partyType] } as any);
  });

  it('keeps customers and suppliers apart, each with its total and what is overdue', () => {
    screen.ngOnInit();
    const [customers, suppliers] = screen.sides;
    expect([customers.total, customers.overdue]).toEqual([1000.3, 100.2]);
    expect(customers.rows.map(r => r.partyName)).toEqual(['Late', 'Not late']);
    expect([suppliers.total, suppliers.overdue, suppliers.rows.length]).toEqual([52, 0, 1]);
  });

  it('shows one side when the other cannot be read, and reads that one again', () => {
    answers['SUPPLIER'] = throwError(() => ({ status: 500 }));
    screen.ngOnInit();
    const [customers, suppliers] = screen.sides;
    expect([customers.failed, suppliers.failed]).toEqual([false, true]);
    answers['SUPPLIER'] = of([]);
    screen.load(suppliers);
    expect([suppliers.failed, suppliers.loading, suppliers.rows.length]).toEqual([false, false, 0]);
  });
});
