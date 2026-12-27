import { asList } from '../shared/utils/as-list';

/** The roles of the admin, from the widest to the narrowest. */
export const ROLES = [
  'SUPERADMIN', 'ADMIN', 'ADMIN_RETAILER', 'ADMIN_STORE', 'ADMIN_CATALOGUE', 'ADMIN_ORDER', 'ADMIN_CONTENT',
];

const ADMINS = ['SUPERADMIN', 'ADMIN', 'ADMIN_RETAILER'];

/**
 * What each role may change: a hand-kept copy of `PrivateWriteRoles` in the API, which has no
 * endpoint for it. The API decides; change this list when that class changes.
 */
export const ROLE_AREAS: { key: string; roles: string[] }[] = [
  { key: 'ORDERS', roles: [...ADMINS, 'ADMIN_ORDER'] },
  { key: 'PRODUCTS', roles: [...ADMINS, 'ADMIN_CATALOGUE'] },
  { key: 'STOCK', roles: [...ADMINS, 'ADMIN_CATALOGUE'] },
  { key: 'STORE', roles: [...ADMINS, 'ADMIN_STORE'] },
  { key: 'OFFERS', roles: [...ADMINS, 'ADMIN_STORE'] },
  { key: 'PAYMENT', roles: [...ADMINS, 'ADMIN_STORE'] },
  { key: 'PICTURES', roles: [...ADMINS, 'ADMIN_STORE', 'ADMIN_CONTENT'] },
  { key: 'CONTENT', roles: [...ADMINS, 'ADMIN_CONTENT'] },
  { key: 'USERS', roles: ADMINS },
  { key: 'PLATFORM', roles: ['SUPERADMIN'] },
];

export interface Group {
  id: number;
  name: string;
  type?: string;
}

export interface RoleChoice {
  id: number;
  name: string;
  checked: boolean;
  disabled: boolean;
}

export interface Editor {
  isSuperAdmin: boolean;
  /** Editing one's own account. */
  self: boolean;
}

/** The API repeats a group once per permission. */
export const rolesOf = (user?: { groups?: Group[] } | null): string[] => {
  const names = new Set(asList<Group>(user?.groups).map(group => group.name));
  return [...ROLES.filter(role => names.has(role)), ...[...names].filter(name => !ROLES.includes(name))];
};

/**
 * The roles this editor may give a user. The API checks them again.
 * - Only the platform admin gives ADMIN and ADMIN_RETAILER; nobody gives SUPERADMIN here.
 * - A user is either a retailer's admin or a store's: one excludes the other.
 * - A role the user has can be taken away, but nobody changes their own roles,
 *   and only a platform admin changes a platform admin.
 */
export const roleChoices = (groups: Group[], user: { groups?: Group[] } | null, editor: Editor): RoleChoice[] => {
  const held = rolesOf(user);
  const locked = editor.self || (held.includes('SUPERADMIN') && !editor.isSuperAdmin);
  const refused = (name: string) => name === 'SUPERADMIN'
    || (!editor.isSuperAdmin && (name === 'ADMIN' || name === 'ADMIN_RETAILER'))
    || (name === 'ADMIN_STORE' && held.includes('ADMIN_RETAILER'))
    || (name === 'ADMIN_RETAILER' && held.includes('ADMIN_STORE'));
  return asList<Group>(groups)
    .filter(group => group.type === 'ADMIN' || held.includes(group.name))
    .map(({ id, name }) => ({
      id, name,
      checked: held.includes(name),
      disabled: locked || (!held.includes(name) && refused(name)),
    }));
};
