import { ErpTableComponent } from './erp-table.component';

describe('ErpTableComponent', () => {
  const table = new ErpTableComponent();

  it('tells a date from the label of a totals row', () => {
    expect(table.isDate('2026-12-23')).toBeTrue();
    expect(table.isDate(null)).toBeTrue();
    expect(table.isDate('Total')).toBeFalse();
  });

  it('shows the empty state when the rows are not a list', () => {
    table.rows = {} as any;
    table.ngOnChanges();
    expect(table.rows).toEqual([]);
  });
});
