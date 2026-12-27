import { NavigationEnd } from '@angular/router';
import { Subject } from 'rxjs';

import { ERP_TAB, WorkspaceService } from './workspace.service';

describe('WorkspaceService', () => {
  it('tells the ERP from the store admin and the platform books', () => {
    const events = new Subject<any>();
    const seen: boolean[] = [];
    const sub = new WorkspaceService({ url: '/pages/home', events } as any).erp$.subscribe(erp => seen.push(erp));
    ['/pages/orders', '/pages/erp/dashboard', '/pages/erp/sales?q=1', '/pages/erp/platform', '/pages/erp']
      .forEach((url, id) => events.next(new NavigationEnd(id, url, url)));
    sub.unsubscribe();
    expect(seen).toEqual([false, true, false, true]);
  });

  describe('switching tabs', () => {
    const link = { target: ERP_TAB, href: 'http://localhost/#/pages/erp/dashboard' };
    const click = (tab: any, keys = {}) => {
      const open = spyOn(window, 'open').and.returnValue(tab);
      const event = { currentTarget: link, preventDefault: jasmine.createSpy('preventDefault'), ...keys };
      new WorkspaceService({} as any).open(event as any);
      return { open, event };
    };
    const tabAt = (hash: string) => ({ location: { hash, href: 'as it was' }, focus: jasmine.createSpy('focus') });

    it('shows an open tab as it was left', () => {
      const tab = tabAt('#/pages/erp/sales');
      const { open, event } = click(tab);
      expect(open).toHaveBeenCalledWith('', ERP_TAB);
      expect(tab.location.href).toBe('as it was');
      expect(tab.focus).toHaveBeenCalled();
      expect(event.preventDefault).toHaveBeenCalled();
    });

    ['', '#/auth/login'].forEach(hash => it(`opens the link in a new or signed-out tab (${hash || 'empty'})`, () => {
      const tab = tabAt(hash);
      click(tab);
      expect(tab.location.href).toBe(link.href);
      expect(tab.focus).toHaveBeenCalled();
    }));

    it('leaves Ctrl+click and a blocked tab to the browser', () => {
      const { open, event } = click(null, { ctrlKey: true });
      expect(open).not.toHaveBeenCalled();
      new WorkspaceService({} as any).open({ ...event, ctrlKey: false } as any);
      expect(open).toHaveBeenCalled();
      expect(event.preventDefault).not.toHaveBeenCalled();
    });
  });
});
