import { TestBed } from '@angular/core/testing';
import { NbMenuService, NbSidebarService } from '@nebular/theme';
import { EMPTY, of } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { LayoutService } from '../../../@core/utils';
import { AuthService } from '../../../pages/auth/services/auth.service';
import { UserService } from '../../../pages/shared/services/user.service';
import { SharedUiModule } from '../../../pages/shared/ui/shared-ui.module';
import { HeaderComponent } from './header.component';

describe('HeaderComponent', () => {
  const show = (roles: Record<string, boolean>, profile: any) => {
    signInTestAdmin(roles);
    TestBed.configureTestingModule(adminTestingModule(HeaderComponent, {
      imports: [SharedUiModule],
      providers: [
        { provide: NbMenuService, useValue: { onItemClick: () => EMPTY } },
        { provide: NbSidebarService, useValue: {} },
        { provide: LayoutService, useValue: {} },
        { provide: AuthService, useValue: {} },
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
  });
});
