import { convertToParamMap } from '@angular/router';

import { listChange, listParams, pageInRange, readListQuery, sortChange, totalFrom } from './list-query';

describe('list-query', () => {
  it('reads page, size and sort from the address with defaults', () => {
    expect(readListQuery(convertToParamMap({}))).toEqual({ page: 1, size: 20, sort: null, direction: null });
    expect(readListQuery(convertToParamMap({ page: '3', size: '50', sort: 'name', dir: 'desc' }), { sorts: ['name'] }))
      .toEqual({ page: 3, size: 50, sort: 'name', direction: 'desc' });
  });

  it('ignores a page, size, sort or direction it does not know', () => {
    const query = readListQuery(convertToParamMap({ page: '-2', size: '7', sort: 'password', dir: 'up' }),
      { size: 10, sorts: ['name'] });
    expect(query).toEqual({ page: 1, size: 10, sort: null, direction: null });
    expect(readListQuery(convertToParamMap({ page: 'abc' })).page).toBe(1);
  });

  it('turns the place into API parameters counted from 0', () => {
    expect(listParams({ page: 2, size: 50, sort: null, direction: null })).toEqual({ page: '1', count: '50' });
    expect(listParams({ page: 1, size: 20, sort: 'date', direction: null }))
      .toEqual({ page: '0', count: '20', sort: 'date', direction: 'asc' });
  });

  it('goes back to page 1 on any change and drops empty values', () => {
    expect(listChange({ q: 'para', status: '' })).toEqual({ page: null, q: 'para', status: null });
    expect(listChange({ page: 4 })).toEqual({ page: 4 });
  });

  it('flips the direction of the sorted column and starts another ascending', () => {
    const sortedByName = { page: 3, size: 20, sort: 'name', direction: 'asc' as const };
    expect(sortChange(sortedByName, 'name')).toEqual({ page: null, sort: 'name', dir: 'desc' });
    expect(sortChange({ ...sortedByName, direction: 'desc' }, 'name'))
      .toEqual({ page: null, sort: 'name', dir: 'asc' });
    expect(sortChange(sortedByName, 'date')).toEqual({ page: null, sort: 'date', dir: 'asc' });
  });

  it('finds the last page when a filter leaves fewer pages', () => {
    expect(pageInRange({ page: 5, size: 20, sort: null, direction: null }, 41)).toBe(3);
    expect(pageInRange({ page: 2, size: 20, sort: null, direction: null }, 41)).toBeNull();
    expect(pageInRange({ page: 2, size: 20, sort: null, direction: null }, 0)).toBe(1);
  });

  it('reads the total header', () => {
    expect(totalFrom('12')).toBe(12);
    expect(totalFrom(null)).toBeNull();
    expect(totalFrom('x')).toBeNull();
  });
});
