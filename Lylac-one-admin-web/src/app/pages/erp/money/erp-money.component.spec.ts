import { fakeAsync, tick } from '@angular/core/testing';
import { of } from 'rxjs';

import { ErpMoneyComponent } from './erp-money.component';

describe('ErpMoneyComponent', () => {
  let asked: string[];
  let screen: ErpMoneyComponent;

  const open = (permissions: string[]) => {
    asked = [];
    const get = (path: string) => {
      asked.push(path);
      return of(path === '/expenses/categories' ? [{ id: 1, name: 'Electricity' }, { id: 2, name: 'Rent' }] : []);
    };
    const erp = {
      can: (p: string) => permissions.includes(p), hasFeature: () => true, get, getQuietly: get,
      getPage: () => of({ items: [], total: 0 }),
    };
    screen = new ErpMoneyComponent(erp as any, { success: () => { }, error: () => { } } as any,
      { instant: (k: string) => k, currentLang: 'en' } as any);
    screen.ngOnInit();
  };

  afterEach(() => screen.ngOnDestroy());

  it('chooses a new category at once and keeps the rest of the expense', fakeAsync(() => {
    open(['expenses.manage']);
    Object.assign(screen.expense, { payee: 'Pump', taxableAmount: 500 });
    screen.addingCategory = true;
    screen.categoryAdded({ id: 3, name: 'Fuel' });
    tick();
    expect(screen.categories.map(c => c.name)).toEqual(['Electricity', 'Fuel', 'Rent']);
    expect(screen.expense).toEqual(jasmine.objectContaining({ categoryId: 3, payee: 'Pump', taxableAmount: 500 }));
    expect(screen.addingCategory).toBeFalse();
    expect(screen.expenseSelects[0].options.map(o => o.label)).toContain('Fuel');
  }));

  it('reads the chart of accounts only for staff who add categories and may see it', () => {
    open(['expenses.manage']);
    expect(asked).not.toContain('/accounting/accounts');
    open(['accounting.view']);
    expect(asked).not.toContain('/accounting/accounts');
    open(['expenses.manage', 'accounting.view']);
    expect(asked).toContain('/accounting/accounts');
  });
});
