import { TestBed } from '@angular/core/testing';
import { NbDialogService } from '@nebular/theme';
import { TranslateService } from '@ngx-translate/core';
import { BehaviorSubject, EMPTY, of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../testing/admin-testing';
import { ErpService } from './erp/services/erp.service';
import { PagesComponent } from './pages.component';
import { ConnectionStatusService } from './shared/services/connection-status.service';
import { CrudService } from './shared/services/crud.service';
import { StorefrontFeaturesService } from './shared/services/storefront-features.service';
import { WorkspaceService } from './shared/services/workspace.service';

describe('PagesComponent, the store admin and the ERP', () => {
  let erp$: BehaviorSubject<boolean>;
  let tabName: string;
  const open = (role: string, erp: any) => {
    signInTestAdmin({ [role]: true });
    erp$ = new BehaviorSubject(false);
    const get = jasmine.createSpy('get').and.returnValue(erp ? of(erp) : throwError(() => ({ status: 404 })));
    TestBed.configureTestingModule(adminTestingModule(PagesComponent, { providers: [
      { provide: CrudService, useValue: { get } },
      { provide: ConnectionStatusService, useValue: { getStatusConnection: () => EMPTY } },
      { provide: StorefrontFeaturesService, useValue: { features: () => EMPTY } },
      { provide: WorkspaceService, useValue: { erp$ } },
    ] }));
    const page = TestBed.createComponent(PagesComponent).componentInstance;
    const shown = () => page.erpMenu.filter(i => !i.hidden).map(i => i.link.split('/').pop());
    return { get, page, shown };
  };
  const context = { activated: true, owner: false, permissions: ['sales.view'], features: ['sales', 'inventory'] };

  beforeEach(() => tabName = window.name);
  afterEach(() => {
    window.name = tabName;
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('shows staff the ERP parts their plan and permissions cover', () => {
    const { shown } = open('isAdminOrder', context);
    expect(shown()).toEqual(['dashboard', 'sales', 'settings']);
  });

  it('follows a change of the ERP context', () => {
    const { shown } = open('isAdmin', { ...context, activated: false, owner: true });
    expect(shown()).toEqual(['dashboard']);
    TestBed.inject(ErpService).context$.next({ ...context, owner: true } as any);
    expect(shown()).toContain('inventory');
  });

  it('names the tab after the open workspace and searches its pages only', () => {
    const { page } = open('isAdminOrder', context);
    const dialogs = TestBed.inject(NbDialogService).open as jasmine.Spy;
    const links = () => {
      page.openPalette();
      return dialogs.calls.mostRecent().args[1].context.entries.map((e: any) => e.link);
    };
    expect(page.erpMode).toBeFalse();
    expect(window.name).toBe('lylac-store-admin');
    expect(links().some((l: string) => l.startsWith('/pages/erp'))).toBeFalse();

    erp$.next(true);
    expect(page.erpMode).toBeTrue();
    expect(window.name).toBe('lylac-erp');
    expect(links().every((l: string) => l.startsWith('/pages/erp'))).toBeTrue();
  });

  it('leaves staff without the ERP without a context, so without the ERP button', () => {
    open('isAdminContent', null);
    expect(TestBed.inject(ErpService).context$.value).toBeNull();
  });

  it('stops following the language when it closes', () => {
    const { page } = open('isAdmin', context);
    const language = TestBed.inject(TranslateService).onLangChange as any;
    const before = language.observers.length;
    page.ngOnDestroy();
    expect(language.observers.length).toBe(before - 1);
  });

  it('does not ask for a pharmacy context as the platform admin', () => {
    expect(open('isSuperadmin', null).get).not.toHaveBeenCalled();
  });
});
