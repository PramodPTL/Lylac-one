import { of } from 'rxjs';

import { applyErpAccess, erpMenuItems } from './erp-menu';
import { ErpComponent } from './erp.component';
import { ErpService } from './services/erp.service';

describe('ERP side menu', () => {
  const inactive = { activated: false, owner: true, permissions: [], features: [], branches: [] } as any;
  const active = { ...inactive, activated: true, features: ['inventory'] };

  it('puts Stock count third last, before Audit and Settings', () => {
    expect(erpMenuItems().slice(-3).map(item => item.key))
      .toEqual(['ERP.NAV.COUNTS', 'ERP.NAV.AUDIT', 'ERP.NAV.SETTINGS']);
  });

  it('shows the other sections once a screen inside activates the business', () => {
    let current = inactive;
    const erp = new ErpService({ get: () => of(current) } as any, null);
    const shell = new ErpComponent(erp, null);
    const menu = erpMenuItems();
    const sub = erp.context$.subscribe(() => applyErpAccess(menu, erp));
    const shown = () => menu.filter(item => !item.hidden).map(item => item.link.replace('/pages/erp/', ''));

    shell.ngOnInit();
    expect(shown()).toEqual(['dashboard']);

    current = active;
    erp.loadContext().subscribe();
    expect(shown()).toEqual(['dashboard', 'products', 'inventory', 'counts', 'audit', 'settings']);
    shell.ngOnDestroy();
    sub.unsubscribe();
  });
});
