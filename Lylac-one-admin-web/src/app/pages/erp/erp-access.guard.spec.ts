import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, Routes, ROUTES, UrlTree } from '@angular/router';
import { isObservable, of, throwError } from 'rxjs';

import { signOutTestAdmin } from '../../../testing/admin-testing';
import { CrudService } from '../shared/services/crud.service';
import { RoleGuard } from '../shared/guards/role.guard';
import { ErpAccessGuard } from './erp-access.guard';
import { erpMenuItems } from './erp-menu';
import { ErpRoutingModule } from './erp-routing.module';
import { ErpService } from './services/erp.service';

describe('ErpAccessGuard', () => {
  let get: jasmine.Spy;
  const seller: any = { activated: true, owner: false, permissions: ['sales.view'], features: ['sales', 'inventory'] };

  beforeEach(() => {
    get = jasmine.createSpy('get');
    TestBed.configureTestingModule({ providers: [provideRouter([]), { provide: CrudService, useValue: { get } }] });
  });
  afterEach(() => signOutTestAdmin());

  /** True, or the address the visitor is sent to. */
  const open = (path: string) => {
    let answer: boolean | UrlTree;
    const given = TestBed.inject(ErpAccessGuard).canActivateChild({ routeConfig: { path } } as any);
    (isObservable(given) ? given : of(given)).subscribe(value => answer = value);
    return answer instanceof UrlTree ? TestBed.inject(Router).serializeUrl(answer) : answer;
  };

  it('opens what the ERP menu offers and sends the rest to the ERP dashboard', () => {
    TestBed.inject(ErpService).context$.next(seller);
    expect(['dashboard', 'sales', 'settings'].map(open)).toEqual([true, true, true]);
    // the plan has inventory, but not this person; accounting is in neither
    expect(['inventory', 'accounting', 'employees', 'audit', 'unknown'].map(open))
      .toEqual(Array(5).fill('/pages/erp/dashboard'));
    expect(get).not.toHaveBeenCalled();
  });

  it('reads the context first when a screen is opened from a link', () => {
    get.and.returnValue(of(seller));
    expect(open('sales')).toBeTrue();
    expect(get).toHaveBeenCalledOnceWith('/v1/private/erp/context');
  });

  it('leaves the dashboard open before the ERP is activated, and to say that there is no access', () => {
    get.and.returnValue(throwError(() => ({ status: 403 })));
    expect([open('dashboard'), open('sales')]).toEqual([true, '/pages/erp/dashboard']);
    get.and.returnValue(of({ ...seller, activated: false, owner: true }));
    expect(open('settings')).toBe('/pages/erp/dashboard');
  });
});

describe('ERP routes', () => {
  let routes: Routes;
  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [ErpRoutingModule] });
    routes = TestBed.inject(ROUTES).flat();
  });

  it('keep the platform\'s books for the platform admin', () => {
    const platform = routes.find(route => route.path === 'platform');
    expect(platform.canActivate).toEqual([RoleGuard]);
    expect(platform.data).toEqual({ only: ['isSuperadmin'] });
  });

  it('are all guarded by the menu, so each screen has its entry there', () => {
    const shell = routes.find(route => !!route.children);
    expect(shell.canActivateChild).toEqual([ErpAccessGuard]);
    const screens = shell.children.filter(route => !!route.component).map(route => `/pages/erp/${route.path}`);
    expect(screens).toEqual(jasmine.arrayWithExactContents(erpMenuItems().map(item => item.link)));
  });
});
