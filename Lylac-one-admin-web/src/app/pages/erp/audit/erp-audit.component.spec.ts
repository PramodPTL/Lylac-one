import { convertToParamMap } from '@angular/router';
import { BehaviorSubject, of, Subject } from 'rxjs';

import { ErpAuditComponent } from './erp-audit.component';

describe('ErpAuditComponent', () => {
  let address: BehaviorSubject<any>;
  let router: any;
  let language: Subject<any>;
  let getPage: jasmine.Spy;
  let screen: ErpAuditComponent;
  const reads = () => getPage.calls.allArgs().filter(a => a[0] === '/audit').map(a => a[1]);

  beforeEach(() => {
    address = new BehaviorSubject(convertToParamMap({ module: 'MONEY', page: '2', sort: 'user', dir: 'asc' }));
    router = { navigate: jasmine.createSpy('navigate') };
    language = new Subject();
    getPage = jasmine.createSpy('getPage').and.returnValue(of({
      items: [{ id: 1, module: 'MONEY' }, { id: 2, module: 'BRAND_NEW' }], total: 60,
    }));
    screen = new ErpAuditComponent({ getPage, getQuietly: () => of({ users: ['asha'], actions: ['SELL'] }) } as any,
      router, { queryParamMap: address } as any,
      { instant: (k: string) => k, currentLang: 'en', onLangChange: language } as any);
    screen.ngOnInit();
  });

  afterEach(() => screen.ngOnDestroy());

  it('reads the trail as the address says, newest first when it says nothing', () => {
    expect(reads()).toEqual([{ module: 'MONEY', page: '1', count: '25', sort: 'user', direction: 'asc' }]);
    address.next(convertToParamMap({ sort: 'before_json' }));
    expect(reads().pop()).toEqual({ page: '0', count: '25', sort: 'date', direction: 'desc' });
  });

  it('puts a chosen filter in the address and goes back to page 1', () => {
    screen.events.setFilters({ user: 'asha' });
    expect(router.navigate.calls.mostRecent().args[1])
      .toEqual(jasmine.objectContaining({ queryParams: { page: null, user: 'asha' }, queryParamsHandling: 'merge' }));
    screen.events.clearFilters();
    expect(router.navigate.calls.mostRecent().args[1].queryParams)
      .toEqual({ page: null, q: null, from: null, to: null, user: null, action: null, module: null });
  });

  it('names the modules as the menu does, again after the language changes, and offers who and what there is', () => {
    expect(screen.events.rows.map(r => r.moduleName)).toEqual(['ERP.NAV.MONEY', 'ERP.AUD.OTHER']);
    expect(screen.selects.map(s => s.options.length)).toEqual([1, 1, 13]);
    const before = reads().length;
    language.next({});
    expect(reads().length).toBe(before + 1);
  });
});
