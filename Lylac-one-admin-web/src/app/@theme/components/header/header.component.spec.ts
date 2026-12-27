import { TestBed } from '@angular/core/testing';
import { RouterModule } from '@angular/router';
import { NbMenuService, NbSidebarService } from '@nebular/theme';
import { TranslateService } from '@ngx-translate/core';
import { BehaviorSubject, of, Subject } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { LayoutService } from '../../../@core/utils';
import { AuthService } from '../../../pages/auth/services/auth.service';
import { ErpService } from '../../../pages/erp/services/erp.service';
import { UserService } from '../../../pages/shared/services/user.service';
import { WorkspaceService } from '../../../pages/shared/services/workspace.service';
import { SharedUiModule } from '../../../pages/shared/ui/shared-ui.module';
import { HeaderComponent } from './header.component';

describe('HeaderComponent', () => {
  let clicks: Subject<any>;

  const show = (roles: Record<string, boolean>, profile: any, erp = false, context: any = null) => {
    signInTestAdmin(roles);
    clicks = new Subject();
    TestBed.configureTestingModule(adminTestingModule(HeaderComponent, {
      imports: [RouterModule, SharedUiModule],
      providers: [
        { provide: NbMenuService, useValue: { onItemClick: () => clicks } },
        { provide: NbSidebarService, useValue: {} },
        { provide: LayoutService, useValue: {} },
        { provide: AuthService, useValue: {} },
        { provide: ErpService, useValue: { context$: new BehaviorSubject(context) } },
        { provide: WorkspaceService, useValue: { erp$: of(erp) } },
        { provide: UserService, useValue: {
          getUserProfile: () => of({ firstName: 'Asha', lastName: 'Rao' }),
          getMerchant: () => of({ name: 'City Care', profile }),
        } },
      ],
    }));
    const fixture = TestBed.createComponent(HeaderComponent);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  };

  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
    localStorage.removeItem('lang');
  });

  it('names the store, its status and its live address', () => {
    const header = show({ isAdmin: true }, { slug: 'city-care', acceptingOrders: true });
    expect(header.textContent).toContain('City Care');
    expect(header.textContent).toContain('STORE_STATUS.LIVE');
    expect(header.querySelector('.ly-live').getAttribute('href')).toMatch(/\/city-care$/);
  });

  it('offers no live store without an address', () => {
    expect(show({ isAdmin: true }, { slug: null }).querySelector('.ly-live')).toBeNull();
  });

  it('shows the platform admin no single store', () => {
    const header = show({ isSuperadmin: true }, { slug: 'default' });
    expect(header.textContent).toContain('HEADER.PLATFORM');
    expect(header.textContent).not.toContain('City Care');
    expect(header.querySelector('.ly-live')).toBeNull();
    expect(header.querySelector('.ly-switch')).toBeNull();
  });

  it('opens the ERP in its own tab, for those who have it', () => {
    const button = show({ isAdmin: true }, {}, false, {}).querySelector('.ly-switch');
    expect(button.textContent).toContain('HEADER.OPEN_ERP');
    expect(button.getAttribute('href')).toBe('/pages/erp/dashboard');
    expect(button.getAttribute('target')).toBe('lylac-erp');
  });

  it('has no ERP button for staff without the ERP', () => {
    expect(show({ isAdminContent: true }, {}).querySelector('.ly-switch')).toBeNull();
  });

  it('leads from the ERP back to the store admin, also when the ERP refuses the user', () => {
    const header = show({ isAdmin: true }, {}, true, null);
    const button = header.querySelector('.ly-switch');
    expect(button.textContent).toContain('HEADER.OPEN_STORE_ADMIN');
    expect(button.getAttribute('href')).toBe('/pages/home');
    expect(button.getAttribute('target')).toBe('lylac-store-admin');
    expect(header.querySelector('.ly-logo').getAttribute('href')).toBe('/pages/erp/dashboard');
  });

  it('changes to the language chosen in its menu and remembers it', () => {
    show({ isAdmin: true }, { slug: 'city-care' });
    clicks.next({ tag: 'language', item: { title: 'ਪੰਜਾਬੀ', data: 'pa' } });
    expect(TestBed.inject(TranslateService).currentLang).toBe('pa');
    expect(localStorage.getItem('lang')).toBe('pa');
  });
});
