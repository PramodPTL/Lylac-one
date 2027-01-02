import { convertToParamMap } from '@angular/router';
import { BehaviorSubject, of, Subject } from 'rxjs';

import { ErpImportsComponent } from './erp-imports.component';

describe('ErpImportsComponent', () => {
  let address: BehaviorSubject<any>;
  let router: any;
  let getPage: jasmine.Spy;
  let screen: ErpImportsComponent;
  let post: jasmine.Spy;

  beforeEach(() => {
    address = new BehaviorSubject(convertToParamMap({ q: 'may', status: 'VALID', size: '50' }));
    router = { navigate: jasmine.createSpy('navigate') };
    getPage = jasmine.createSpy('getPage').and.returnValue(of({
      items: [{ id: 1, kind: 'CUSTOMERS', status: 'VALID' }], total: 1,
    }));
    localStorage.removeItem('lylac.import-columns');
    post = jasmine.createSpy('post').and.returnValue(of({ id: 2, status: 'VALID', errors: [] }));
    const get = (path: string) => of(path === '/imports/templates/PRODUCTS/columns'
      ? { columns: ['sku', 'name', 'price'], required: ['sku', 'name', 'price'] }
      : { columns: ['name', 'phone'], required: ['name'] });
    screen = new ErpImportsComponent({ getPage, get, post } as any,
      { success: () => { } } as any,
      { instant: (k: string) => k, currentLang: 'en', onLangChange: new Subject() } as any,
      router, { queryParamMap: address } as any);
    screen.ngOnInit();
  });

  afterEach(() => screen.ngOnDestroy());

  it('reads the earlier files as the address says', () => {
    expect(getPage).toHaveBeenCalledOnceWith('/imports',
      { q: 'may', status: 'VALID', page: '0', count: '50', sort: 'date', direction: 'desc' });
    expect(screen.history.rows[0]).toEqual(jasmine.objectContaining({
      kindName: 'ERP.IMP.KINDS.CUSTOMERS', statusName: 'ERP.IMP.STATUSES.VALID',
    }));
    screen.history.setSort({ sort: 'name', direction: 'asc' });
    expect(router.navigate.calls.mostRecent().args[1].queryParams).toEqual({ page: null, sort: 'name', dir: 'asc' });
  });

  it('reads the list again after a file is checked', () => {
    screen.openFile([['sku', 'name', 'price'], ['1', 'A', '2']]);
    screen.check();
    expect(screen.result.id).toBe(2);
    expect(getPage).toHaveBeenCalledTimes(2);
  });

  it('sends the columns of any file under our names', () => {
    screen.openFile([['Item Name', 'Shelf', 'MRP', 'Code'], ['Dolo, 650', 'A1', '30.91', 'D1']]);
    expect(screen.ready).toBeTrue();
    screen.check();
    expect(post.calls.mostRecent().args[1]).toEqual(jasmine.objectContaining({
      kind: 'PRODUCTS', content: 'sku,name,price\r\nD1,"Dolo, 650",30.91\r\n' }));
  });

  it('waits until every needed column is matched, and matches again for another kind of file', () => {
    screen.openFile([['Name', 'Mobile'], ['Asha', '98']]);
    expect(screen.ready).toBeFalse();
    screen.chooseKind('CUSTOMERS');
    expect(screen.match).toEqual({ name: 0, phone: 1 });
    expect(screen.ready).toBeTrue();
  });

  it('says a file is too long instead of sending it', () => {
    screen.openFile([['sku', 'name', 'price'], ...Array.from({ length: 5001 }, (_, i) => [`S${i}`, 'N', '1'])]);
    screen.check();
    expect(screen.failure).toBe('ERP.FILE.TOO_BIG');
    expect(post).not.toHaveBeenCalled();
  });
});
