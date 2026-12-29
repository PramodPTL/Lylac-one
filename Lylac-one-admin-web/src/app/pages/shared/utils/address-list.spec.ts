import { convertToParamMap } from '@angular/router';
import { of } from 'rxjs';

import { AddressList } from './address-list';

describe('AddressList', () => {
  let asked: Record<string, string>[];
  let went: any[];
  let list: AddressList;
  const at = (params: Record<string, string>) => list.read(convertToParamMap(params));
  const start = (total = 60) => {
    asked = [];
    went = [];
    const router = { navigate: (_: any, extras: any) => went.push(extras) } as any;
    list = new AddressList(p => {
      asked.push(p);
      return of({ items: Number(p.page) * Number(p.count) < total ? [{ id: 1 }] : [], total });
    }, router, {} as any, { sort: 'expiry', direction: 'asc', sorts: ['expiry', 'value'], filters: ['q', 'status'] });
  };

  it('reads its place from the address and starts on page 1 of 25 in its own order', () => {
    start();
    at({ tab: 'expiry' });
    expect(asked[0]).toEqual({ page: '0', count: '25', sort: 'expiry', direction: 'asc' });
    expect(list.filtered).toBeFalse();
    at({ page: '2', size: '50', sort: 'value', dir: 'desc', q: 'dolo', status: '30' });
    expect(asked[1]).toEqual({ q: 'dolo', status: '30', page: '1', count: '50', sort: 'value', direction: 'desc' });
    expect(list.filtered).toBeTrue();
  });

  it('ignores a size or sort it does not offer', () => {
    start();
    at({ size: '20', sort: 'password', dir: 'desc' });
    expect(asked[0]).toEqual({ page: '0', count: '25', sort: 'expiry', direction: 'asc' });
  });

  it('only changes the address: a filter, sort or size goes back to page 1', () => {
    start();
    list.setFilters({ q: 'dolo', status: '' });
    list.setSort({ sort: 'value', direction: 'desc' });
    list.setSize(100);
    list.setPage(3);
    list.clearFilters();
    expect(went.map(w => w.queryParams)).toEqual([
      { page: null, q: 'dolo', status: null }, { page: null, sort: 'value', dir: 'desc' }, { page: null, size: 100 },
      { page: 3 }, { page: null, q: null, status: null },
    ]);
    expect(went.every(w => w.queryParamsHandling === 'merge')).toBeTrue();
    expect(asked).toEqual([]);
  });

  it('goes to the last page when the address asks for one past the end, without a step in Back', () => {
    start(60);
    at({ page: '9' });
    expect(went.map(w => [w.queryParams, w.replaceUrl])).toEqual([[{ page: 3 }, true]]);
  });
});
