import { TestBed } from '@angular/core/testing';
import { EMPTY, of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../testing/admin-testing';
import { ErpService } from './erp/services/erp.service';
import { PagesComponent } from './pages.component';
import { ConnectionStatusService } from './shared/services/connection-status.service';
import { CrudService } from './shared/services/crud.service';
import { StorefrontFeaturesService } from './shared/services/storefront-features.service';

describe('PagesComponent, ERP in the side menu', () => {
  const open = (role: string, erp: any) => {
    signInTestAdmin({ [role]: true });
    const get = jasmine.createSpy('get').and.returnValue(erp ? of(erp) : throwError(() => ({ status: 404 })));
    TestBed.configureTestingModule(adminTestingModule(PagesComponent, { providers: [
      { provide: CrudService, useValue: { get } },
      { provide: ConnectionStatusService, useValue: { getStatusConnection: () => EMPTY } },
      { provide: StorefrontFeaturesService, useValue: { features: () => EMPTY } },
    ] }));
    const page = TestBed.createComponent(PagesComponent).componentInstance;
    const group = page.menu.find((item: any) => item.key === 'COMPONENTS.ERP');
    const shown = () => group.children.filter((i: any) => !i.hidden).map((i: any) => i.link.split('/').pop());
    return { get, group, shown };
  };
  const context = { activated: true, owner: false, permissions: ['sales.view'], features: ['sales', 'inventory'] };

  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('shows staff the ERP parts their plan and permissions cover', () => {
    const { group, shown } = open('isAdminOrder', context);
    expect(group.hidden).toBeFalse();
    expect(shown()).toEqual(['dashboard', 'sales', 'settings']);
  });

  it('follows a change of the ERP context', () => {
    const { shown } = open('isAdmin', { ...context, activated: false, owner: true });
    expect(shown()).toEqual(['dashboard']);
    TestBed.inject(ErpService).context$.next({ ...context, owner: true } as any);
    expect(shown()).toContain('inventory');
  });

  it('has no ERP group for staff without the ERP', () => {
    expect(open('isAdminContent', null).group.hidden).toBeTrue();
  });

  it('does not ask for a pharmacy context as the platform admin', () => {
    const { get, group } = open('isSuperadmin', null);
    expect(get).not.toHaveBeenCalled();
    expect(group).toBeUndefined();
  });
});
