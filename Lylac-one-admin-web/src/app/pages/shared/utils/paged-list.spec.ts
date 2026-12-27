import { of, Subject, throwError } from 'rxjs';

import { ListPage, PagedList } from './paged-list';

describe('PagedList', () => {
  const pages = (total: number, size: number) => (params: Record<string, string>) => {
    const page = Number(params.page);
    const from = page * Number(params.count);
    const items = Array.from({ length: Math.max(0, Math.min(size, total - from)) }, (_, i) => ({ n: from + i }));
    return of<ListPage<{ n: number }>>({ items, total });
  };

  beforeEach(() => sessionStorage.clear());

  it('asks for one page with its filters and sort, and keeps the total', () => {
    const asked: Record<string, string>[] = [];
    const list = new PagedList(p => {
      asked.push(p);
      return pages(45, 20)(p);
    }, { sort: 'date', direction: 'desc', filters: { status: 'ACTIVE' } });
    list.load();
    expect(asked[0]).toEqual({ status: 'ACTIVE', page: '0', count: '20', sort: 'date', direction: 'desc' });
    expect([list.rows.length, list.total, list.loading]).toEqual([20, 45, false]);

    list.setPage(3);
    expect(list.rows.length).toBe(5);
    list.setFilters({ q: 'para', status: '' });
    expect(asked[asked.length - 1]).toEqual({ q: 'para', page: '0', count: '20', sort: 'date', direction: 'desc' });
  });

  it('goes back to page 1 when the size or the sort changes', () => {
    const list = new PagedList(pages(100, 50));
    list.setPage(2);
    list.setSize(50);
    expect(list.query.page).toBe(1);
    list.setPage(2);
    list.setSort({ sort: 'name', direction: 'asc' });
    expect(list.query).toEqual({ page: 1, size: 50, sort: 'name', direction: 'asc' });
  });

  it('moves to the last page when the page shown no longer exists', () => {
    const list = new PagedList(pages(30, 20));
    list.query = { ...list.query, page: 4 };
    list.load();
    expect([list.query.page, list.rows.length]).toEqual([2, 10]);
  });

  it('drops an answer a newer request overtook, and shows a failure', () => {
    const slow = new Subject<ListPage<number>>();
    let calls = 0;
    const list = new PagedList<number>(() => (++calls === 1 ? slow : of({ items: [2], total: 1 })));
    list.load();
    list.load();
    slow.next({ items: [1], total: 1 });
    expect(list.rows).toEqual([2]);

    const failing = new PagedList(() => throwError(() => new Error('down')));
    failing.load();
    expect([failing.failed, failing.loading, failing.rows]).toEqual([true, false, []]);
  });

  it('comes back where it was left when it has a storage key', () => {
    const first = new PagedList(pages(100, 20), { storageKey: 'erp-test' });
    first.setFilters({ q: 'dolo' });
    first.setPage(3);
    const again = new PagedList(pages(100, 20), { storageKey: 'erp-test' });
    expect([again.query.page, again.filters.q]).toEqual([3, 'dolo']);
  });
});
