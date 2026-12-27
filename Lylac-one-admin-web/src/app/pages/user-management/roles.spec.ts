import { ROLE_AREAS, roleChoices, ROLES, rolesOf } from './roles';

const GROUPS = [...ROLES.map((name, i) => ({ id: i + 1, name, type: 'ADMIN' })),
  { id: 9, name: 'CUSTOMER', type: 'CUSTOMER' }];
const userWith = (...names: string[]) => ({ groups: names.map(name => ({ id: 1, name })) });
const PLATFORM = { isSuperAdmin: true, self: false };
const OWNER = { isSuperAdmin: false, self: false };
const open = choices => choices.filter(c => !c.disabled).map(c => c.name);

describe('roles', () => {
  it('names each role of a user once, in a fixed order', () => {
    expect(rolesOf(userWith('ADMIN_ORDER', 'ADMIN_ORDER', 'ADMIN'))).toEqual(['ADMIN', 'ADMIN_ORDER']);
    expect(rolesOf(null)).toEqual([]);
  });

  it('lets a store admin give only the roles of store staff', () => {
    const choices = roleChoices(GROUPS, null, OWNER);
    expect(choices.map(c => c.name)).toEqual(ROLES);
    expect(open(choices)).toEqual(['ADMIN_STORE', 'ADMIN_CATALOGUE', 'ADMIN_ORDER', 'ADMIN_CONTENT']);
  });

  it('lets a platform admin give every role but their own kind', () => {
    expect(open(roleChoices(GROUPS, null, PLATFORM))).toEqual(ROLES.filter(role => role !== 'SUPERADMIN'));
  });

  it('keeps the roles of a store and of a group apart', () => {
    expect(open(roleChoices(GROUPS, userWith('ADMIN_STORE'), PLATFORM))).not.toContain('ADMIN_RETAILER');
    expect(open(roleChoices(GROUPS, userWith('ADMIN_RETAILER'), PLATFORM))).not.toContain('ADMIN_STORE');
  });

  it('lets a role the user has be taken away', () => {
    const admin = roleChoices(GROUPS, userWith('ADMIN'), OWNER).find(c => c.name === 'ADMIN');
    expect(admin).toEqual(jasmine.objectContaining({ checked: true, disabled: false }));
  });

  it('locks one\'s own roles, and those of a platform admin for everybody else', () => {
    expect(open(roleChoices(GROUPS, userWith('ADMIN'), { isSuperAdmin: true, self: true }))).toEqual([]);
    expect(open(roleChoices(GROUPS, userWith('SUPERADMIN'), OWNER))).toEqual([]);
  });

  it('describes areas with known roles only', () => {
    ROLE_AREAS.forEach(area => {
      expect(area.roles[0]).toBe('SUPERADMIN');
      area.roles.forEach(role => expect(ROLES).toContain(role));
    });
  });
});
