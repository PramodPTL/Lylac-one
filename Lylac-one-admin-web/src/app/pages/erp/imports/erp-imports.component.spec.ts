import { convertToParamMap } from '@angular/router';
import { BehaviorSubject, of, Subject } from 'rxjs';

import { ErpImportsComponent } from './erp-imports.component';

describe('ErpImportsComponent', () => {
  let address: BehaviorSubject<any>;
  let router: any;
  let getPage: jasmine.Spy;
  let screen: ErpImportsComponent;

  beforeEach(() => {
    address = new BehaviorSubject(convertToParamMap({ q: 'may', status: 'VALID', size: '50' }));
    router = { navigate: jasmine.createSpy('navigate') };
    getPage = jasmine.createSpy('getPage').and.returnValue(of({
      items: [{ id: 1, kind: 'CUSTOMERS', status: 'VALID' }], total: 1,
    }));
    screen = new ErpImportsComponent({ getPage, post: () => of({ id: 2, status: 'VALID', errors: [] }) } as any,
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
    screen.check();
    expect(screen.result.id).toBe(2);
    expect(getPage).toHaveBeenCalledTimes(2);
  });
});
