import { TestBed } from '@angular/core/testing';
import { RouterModule } from '@angular/router';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { adminTestingModule } from '../../../../testing/admin-testing';
import { CategoryService } from '../../catalogue/categories/services/category.service';
import { CurrentStoreService } from '../../shared/services/current-store.service';
import { StoreService } from '../../store-management/services/store.service';
import { SetupChecklistComponent } from './setup-checklist.component';

describe('SetupChecklistComponent', () => {
  let toastr: jasmine.SpyObj<ToastrService>;

  const open = (is: { logo?: boolean; theme?: any; categories?: number; products?: number }) => {
    toastr = jasmine.createSpyObj('ToastrService', ['success', 'error']);
    TestBed.configureTestingModule(adminTestingModule(SetupChecklistComponent, {
      imports: [RouterModule],
      providers: [
        { provide: ToastrService, useValue: toastr },
        { provide: StoreService, useValue: { getStorefrontSettings: () => is.theme || of({ themeConfig: null }) } },
        { provide: CategoryService, useValue: { getListOfCategories: () => of({ recordsTotal: is.categories || 0 }) } },
        { provide: CurrentStoreService, useValue: { liveUrl: () => 'https://shop.test/city-care' } },
      ],
    }));
    const fixture = TestBed.createComponent(SetupChecklistComponent);
    fixture.componentRef.setInput('store', { code: 'TEST_STORE', logo: is.logo ? {} : null });
    fixture.componentRef.setInput('products', is.products);
    fixture.detectChanges();
    const state = () => fixture.componentInstance.steps.map(step => `${step.id}:${step.done}`);
    return { fixture, state, list: fixture.componentInstance };
  };

  afterEach(() => localStorage.removeItem('ly.link-copied.TEST_STORE'));

  it('shows a new store what is missing and where to do it', () => {
    const { fixture, state, list } = open({ products: 4 });
    expect(state()).toEqual(['logo:false', 'theme:false', 'categories:false', 'products:false', 'share:false']);
    expect(list.shown).toBeTrue();
    const links: HTMLAnchorElement[] = [...fixture.nativeElement.querySelectorAll('a')];
    expect(links.map(a => a.getAttribute('href'))).toEqual([
      '/pages/store-management/store-branding/TEST_STORE', '/pages/store-management/store-landing/TEST_STORE',
      '/pages/catalogue/categories', '/pages/catalogue/products',
    ]);
  });

  it('goes away when everything is done, the link being copied last', async () => {
    spyOn(navigator.clipboard, 'writeText').and.resolveTo();
    const { state, list } = open({ logo: true, theme: of({ themeConfig: {} }), categories: 3, products: 5 });
    expect([list.shown, list.doneCount]).toEqual([true, 4]);
    await list.share();
    expect(navigator.clipboard.writeText).toHaveBeenCalledOnceWith('https://shop.test/city-care');
    expect(state()).toContain('share:true');
    expect(list.shown).toBeFalse();
    expect(localStorage.getItem('ly.link-copied.TEST_STORE')).toBe('true');
  });

  it('does not mark the link as shared when copying failed', async () => {
    spyOn(navigator.clipboard, 'writeText').and.rejectWith(new Error('denied'));
    const { state, list } = open({});
    await list.share();
    expect(state()).toContain('share:false');
    expect(toastr.error).toHaveBeenCalledTimes(1);
  });

  it('leaves a step open when its check fails', () => {
    const { state } = open({ logo: true, theme: throwError(() => ({ status: 500 })), categories: 1 });
    expect(state()).toEqual(['logo:true', 'theme:null', 'categories:true', 'products:null', 'share:false']);
  });
});
