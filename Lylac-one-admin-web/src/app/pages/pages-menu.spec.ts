import { MenuItem } from './menu-item';
import { PagesComponent } from './pages.component';
import { platformMenu, storeMenu } from './pages-menu';

describe('side menus', () => {
  // the ERP group follows the ERP context, which pages.component.spec.ts covers
  const ON = { offers: true, reviews: true, articles: true, analytics: true };
  let previous: string | null;
  beforeEach(() => previous = localStorage.getItem('roles'));
  afterEach(() => previous === null ? localStorage.removeItem('roles') : localStorage.setItem('roles', previous));

  /** The menu as this role sees it: keys of the open entries, groups as "group > entry". */
  const visible = (menu: MenuItem[], role: string, features?: any): string[] => {
    localStorage.setItem('roles', JSON.stringify({ [role]: true }));
    PagesComponent.prototype.checkAccess(menu, features);
    const keys = (items: MenuItem[], prefix = ''): string[] => items.filter(i => !i.hidden)
      .flatMap(i => i.children ? keys(i.children, `${prefix}${i.key} > `) : [prefix + i.key]);
    return keys(menu);
  };
  const top = (keys: string[]) => [...new Set(keys.map(k => k.split(' > ')[0]))];

  it('gives a store owner the daily work first', () => {
    const keys = visible(storeMenu('CITY'), 'isAdmin', ON);

    expect(top(keys)).toEqual(['NAV.DASHBOARD', 'NAV.ORDERS', 'NAV.PRODUCTS', 'NAV.CATEGORIES', 'NAV.CUSTOMERS',
      'NAV.STOREFRONT', 'COMPONENTS.STORE_OFFERS', 'COMPONENTS.STORE_REVIEWS', 'COMPONENTS.STORE_ACTIVITY',
      'NAV.SETTINGS', 'COMPONENTS.ERP', 'NAV.ADVANCED']);
    expect(keys).toContain('NAV.ADVANCED > NAV.TAX > COMPONENTS.TAX_RATE');
  });

  it('hides what is switched off, also until the switches are known', () => {
    [undefined, { ...ON, offers: false }].forEach(features =>
      expect(visible(storeMenu('CITY'), 'isAdmin', features)).not.toContain('COMPONENTS.STORE_OFFERS'));
  });

  it('shows single-role staff only their part', () => {
    const staff: Record<string, string[]> = {
      isAdminOrder: ['NAV.DASHBOARD', 'NAV.ORDERS', 'NAV.CUSTOMERS', 'COMPONENTS.ERP'],
      isAdminCatalogue: ['NAV.DASHBOARD', 'NAV.PRODUCTS', 'COMPONENTS.ERP', 'NAV.ADVANCED'],
      isAdminContent: ['NAV.DASHBOARD', 'COMPONENTS.ERP', 'NAV.ADVANCED'],
      isAdminStore: ['NAV.DASHBOARD', 'NAV.STOREFRONT', 'COMPONENTS.STORE_OFFERS', 'COMPONENTS.STORE_REVIEWS',
        'COMPONENTS.STORE_ACTIVITY', 'NAV.SETTINGS', 'COMPONENTS.ERP', 'NAV.ADVANCED'],
    };
    Object.keys(staff).forEach(role => expect(top(visible(storeMenu('CITY'), role, ON))).toEqual(staff[role]));

    expect(visible(storeMenu('CITY'), 'isAdminCatalogue', ON).filter(k => k.startsWith('NAV.ADVANCED')))
      .toEqual(jasmine.arrayWithExactContents([
        'PRODUCT_ORDERING', 'BRANDS', 'PRODUCTS_GROUPS', 'OPTIONS_LIST', 'OPTIONS_VALUES_LIST', 'OPTION_SET_LIST',
        'VARIATIONS_LIST', 'PRODUCT_TYPES'].map(k => `NAV.ADVANCED > NAV.CATALOGUE_SETUP > COMPONENTS.${k}`)));
  });

  it('gives the platform admin the platform, without the pharmacy ERP', () => {
    const keys = visible(platformMenu(), 'isSuperadmin', ON);

    expect(top(keys)).toEqual(['NAV.OVERVIEW', 'NAV.STORES', 'NAV.ORDERS', 'NAV.PRODUCTS', 'NAV.CATEGORIES',
      'NAV.CUSTOMERS', 'NAV.USERS_AND_ROLES', 'NAV.PLATFORM_SETTINGS', 'COMPONENTS.PLATFORM_ERP', 'NAV.ADVANCED']);
    expect(keys).toContain('NAV.PLATFORM_SETTINGS > COMPONENTS.PLATFORM_ARTICLES');
  });

  it('opens the storefront editor of the own store', () => {
    expect(storeMenu('CITY').find(i => i.key === 'NAV.STOREFRONT').link)
      .toBe('/pages/store-management/store-landing/CITY');
  });
});
