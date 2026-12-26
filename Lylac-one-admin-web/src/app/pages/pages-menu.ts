import { erpMenuItems } from './erp/erp-menu';
import { MenuItem } from './menu-item';
import { environment } from '../../environments/environment';

/**
 * Side menus: the store's own (daily work first, set-up under "Advanced") and the platform admin's.
 * Guards only shape the menu; the route guards and the API decide what a role may do.
 */
type Role = 'isSuperadmin' | 'isAdmin' | 'isAdminRetail' | 'isAdminStore' | 'isAdminCatalogue'
  | 'isAdminOrder' | 'isAdminContent';

const has = (...roles: Role[]) => () => {
  const mine = JSON.parse(localStorage.getItem('roles')) || {};
  return roles.some(role => mine[role]);
};

const ADMINS: Role[] = ['isSuperadmin', 'isAdmin', 'isAdminRetail'];
/** Key of the ERP group, whose entries depend on the ERP context instead of on roles. */
export const ERP_GROUP = 'COMPONENTS.ERP';

const anAdmin = has(...ADMINS);
const storeRole = has(...ADMINS, 'isAdminStore');
const catalogueRole = has(...ADMINS, 'isAdminCatalogue');
const orderRole = has(...ADMINS, 'isAdminOrder');
const contentRole = has(...ADMINS, 'isAdminContent');
/** In marketplace mode categories are shared by all stores, so only the platform admin edits them. */
const categoryRole = environment.mode === 'MARKETPLACE' ? has('isSuperadmin') : anAdmin;

const item = (key: string, link: string, guard?: () => boolean, more: Partial<MenuItem> = {}): MenuItem =>
  ({ key, title: key, link, guards: guard && [guard], ...more } as MenuItem);

const group = (key: string, children: MenuItem[], more: Partial<MenuItem> = {}): MenuItem =>
  ({ key, title: key, children, ...more } as MenuItem);

/** Also highlighted while one of the area's inner pages is open. */
const area = (icon: string): Partial<MenuItem> => ({ icon, pathMatch: 'prefix' });

const orders = () => item('NAV.ORDERS', '/pages/orders', orderRole, area('shopping-cart-outline'));
const products = () => item('NAV.PRODUCTS', '/pages/catalogue/products', catalogueRole, area('pricetags-outline'));
const categories = () => item('NAV.CATEGORIES', '/pages/catalogue/categories', categoryRole, area('folder-outline'));
const customers = () => item('NAV.CUSTOMERS', '/pages/customer', orderRole, area('people-outline'));

const catalogueSetUp = () => group('NAV.CATALOGUE_SETUP', [
  item('COMPONENTS.PRODUCT_ORDERING', '/pages/catalogue/products/product-ordering', catalogueRole),
  item('COMPONENTS.CATEGORIES_HIERARCHY', '/pages/catalogue/categories/categories-hierarchy', categoryRole),
  item('COMPONENTS.BRANDS', '/pages/catalogue/brands/brands-list', catalogueRole),
  item('COMPONENTS.PRODUCTS_GROUPS', '/pages/catalogue/products-groups/groups-list', catalogueRole),
  item('COMPONENTS.OPTIONS_LIST', '/pages/catalogue/options/options-list', catalogueRole),
  item('COMPONENTS.OPTIONS_VALUES_LIST', '/pages/catalogue/options/options-values-list', catalogueRole),
  item('COMPONENTS.OPTION_SET_LIST', '/pages/catalogue/options/options-set-list', catalogueRole),
  item('COMPONENTS.VARIATIONS_LIST', '/pages/catalogue/options/variations/list', catalogueRole),
  item('COMPONENTS.PRODUCT_TYPES', '/pages/catalogue/types/types-list', catalogueRole),
], { guards: [catalogueRole] });

const content = () => group('COMPONENTS.CONTENT', [
  item('COMPONENTS.CONTENT_PAGES', '/pages/content/pages/list'),
  item('COMPONENTS.CONTENT_BOXES', '/pages/content/boxes/list'),
  item('COMPONENTS.CONTENT_IMAGES', '/pages/content/images/list'),
], { guards: [contentRole] });

const shipping = () => group('COMPONENTS.SHIPPING', [
  item('SHIPPING.EXPEDITION', '/pages/shipping/config'),
  item('COMPONENTS.METHODS', '/pages/shipping/methods'),
  item('SHIPPING.ORIGIN', '/pages/shipping/origin'),
  item('SHIPPING.PACKAGING', '/pages/shipping/packaging'),
], { guards: [storeRole] });

const tax = () => group('NAV.TAX', [
  item('COMPONENTS.TAX_CLASS', '/pages/tax-management/classes-list'),
  item('COMPONENTS.TAX_RATE', '/pages/tax-management/rate-list'),
], { guards: [storeRole] });

const payment = () => item('COMPONENTS.PAYMENT', '/pages/payment/methods', storeRole);

const users = () => group('COMPONENTS.USERS', [
  item('COMPONENTS.USER_LIST', '/pages/user-management/users'),
  item('COMPONENTS.CREATE_USER', '/pages/user-management/create-user'),
], { guards: [anAdmin] });

/** Each is shown only while its storefront switch is on (ADR 0044). */
const offers = (icon?: string) =>
  item('COMPONENTS.STORE_OFFERS', '/pages/store-management/offers', storeRole, { icon, storefrontFeature: 'offers' });
const reviews = (icon?: string) =>
  item('COMPONENTS.STORE_REVIEWS', '/pages/store-management/reviews', storeRole, { icon, storefrontFeature: 'reviews' });
const activity = (icon?: string) => item('COMPONENTS.STORE_ACTIVITY', '/pages/store-management/activity', storeRole,
  { icon, storefrontFeature: 'analytics' });

export const storeMenu = (store: string): MenuItem[] => [
  item('NAV.DASHBOARD', '/pages/home', undefined, { icon: 'home-outline', home: true }),
  orders(),
  products(),
  categories(),
  customers(),
  item('NAV.STOREFRONT', `/pages/store-management/store-landing/${store}`, storeRole, { icon: 'browser-outline' }),
  offers('gift-outline'),
  reviews('star-outline'),
  activity('activity-outline'),
  item('NAV.SETTINGS', '/pages/store-management/store', storeRole, { icon: 'settings-2-outline' }),
  // v2 ERP: hidden until the API says what this user may see there (pages.component.ts)
  group(ERP_GROUP, erpMenuItems(), { icon: 'briefcase-outline' }),
  group('NAV.ADVANCED', [
    catalogueSetUp(),
    content(),
    shipping(),
    payment(),
    tax(),
    users(),
    item('COMPONENTS.STORES_LIST', '/pages/store-management/stores-list', anAdmin),
  ], { icon: 'options-2-outline' }),
];

export const platformMenu = (): MenuItem[] => [
  // the platform at a glance: orders today, drug licences, pharmacies gone quiet
  item('NAV.OVERVIEW', '/pages/erp/platform/overview', undefined, { icon: 'home-outline' }),
  item('NAV.STORES', '/pages/store-management/stores-list', undefined, { icon: 'shopping-bag-outline' }),
  orders(),
  products(),
  categories(),
  customers(),
  item('NAV.USERS_AND_ROLES', '/pages/user-management/users', undefined, { icon: 'person-outline' }),
  group('NAV.PLATFORM_SETTINGS', [
    item('COMPONENTS.PLATFORM_ARTICLES', '/pages/store-management/platform-articles', undefined,
      { storefrontFeature: 'articles' }),
    item('COMPONENTS.PLATFORM_REVIEWS', '/pages/store-management/platform-reviews', undefined,
      { storefrontFeature: 'reviews' }),
    payment(),
    shipping(),
    tax(),
  ], { icon: 'settings-2-outline' }),
  // v2 platform ERP: Lylac-One's own books, platform permissions and support access (phase 11)
  item('COMPONENTS.PLATFORM_ERP', '/pages/erp/platform', undefined, { icon: 'layers-outline' }),
  group('NAV.ADVANCED', [
    // only the platform admin opens stores (owner's decision of 2026-12-22, QA-BUG-013)
    item('COMPONENTS.CREATE_STORE', '/pages/store-management/create-store'),
    item('COMPONENTS.STORE', '/pages/store-management/store'),
    offers(),
    reviews(),
    activity(),
    catalogueSetUp(),
    content(),
    item('COMPONENTS.CREATE_USER', '/pages/user-management/create-user'),
  ], { icon: 'options-2-outline' }),
];
