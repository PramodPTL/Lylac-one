import { TestBed } from '@angular/core/testing';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { ConfigService } from '../../shared/services/config.service';
import { UserService } from '../../shared/services/user.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { StoreService } from '../../store-management/services/store.service';
import { ROLES } from '../roles';
import { UserFormComponent } from './user-form.component';

const STAFF = {
  id: 5, firstName: 'Asha', lastName: 'Rao', emailAddress: 'asha@city.test', merchant: 'citycare', active: false,
  defaultLanguage: 'en', groups: [{ id: 6, name: 'ADMIN_ORDER' }, { id: 6, name: 'ADMIN_ORDER' }],
};

describe('UserFormComponent', () => {
  let users: jasmine.SpyObj<UserService>;
  let config: any;
  let stores: any;
  let toastr: jasmine.SpyObj<ToastrService>;

  const open = (user: any, roles: Record<string, boolean> = { isAdmin: true }) => {
    signInTestAdmin(roles);
    TestBed.configureTestingModule(adminTestingModule(UserFormComponent, {
      providers: [
        { provide: ConfigService, useValue: config },
        { provide: StoreService, useValue: stores },
        { provide: UserService, useValue: users },
        { provide: ConfirmService, useValue: jasmine.createSpyObj('ConfirmService', ['ask']) },
        { provide: ToastrService, useValue: toastr },
      ],
    }));
    const fixture = TestBed.createComponent(UserFormComponent);
    fixture.componentRef.setInput('user', user);
    fixture.detectChanges();
    return { form: fixture.componentInstance, el: fixture.nativeElement as HTMLElement, fixture };
  };
  const fillNew = (form: UserFormComponent) => form.form.patchValue({
    firstName: 'A', lastName: 'B', emailAddress: 'a@b.test', password: 'Secret1x', repeatPassword: 'Secret1x',
  });

  beforeEach(() => {
    users = jasmine.createSpyObj('UserService', ['getUserId', 'createUser', 'updateUser', 'checkIfUserExist']);
    users.getUserId.and.returnValue('1');
    users.createUser.and.returnValue(of(null));
    users.updateUser.and.returnValue(of(null));
    config = jasmine.createSpyObj('ConfigService', ['getListOfGroups', 'getListOfGlobalLanguages']);
    config.getListOfGroups.and.returnValue(of(ROLES.map((name, i) => ({ id: i + 1, name, type: 'ADMIN' }))));
    config.getListOfGlobalLanguages.and.returnValue([{ code: 'es' }, { code: 'en' }]);
    stores = jasmine.createSpyObj('StoreService', ['getListOfMerchantStoreNames']);
    stores.getListOfMerchantStoreNames.and.returnValue(of([{ code: 'TEST_STORE', name: 'Test' }]));
    toastr = jasmine.createSpyObj('ToastrService', ['success', 'error']);
  });

  afterEach(signOutTestAdmin);

  it('starts a new user as active, in the signed-in store', () => {
    const { form } = open(undefined);
    expect(form.form.value).toEqual(jasmine.objectContaining({ active: true, store: 'TEST_STORE' }));
  });

  it('makes a user with the chosen roles', () => {
    const { form } = open(undefined);
    fillNew(form);
    form.toggleRole(form.roles.find(role => role.name === 'ADMIN_ORDER'));
    form.save();
    const [body, store] = users.createUser.calls.mostRecent().args;
    expect(store).toBe('TEST_STORE');
    expect(body).toEqual(jasmine.objectContaining({
      userName: 'a@b.test', store: 'TEST_STORE', password: 'Secret1x', groups: [{ id: 6, name: 'ADMIN_ORDER' }],
    }));
  });

  it('needs a role, a good password and the same password twice', () => {
    const { form, el, fixture } = open(undefined);
    fillNew(form);
    form.save();
    fixture.detectChanges();
    expect(el.textContent).toContain('USERS.ROLE_REQUIRED');
    form.toggleRole(form.roles.find(role => role.name === 'ADMIN_ORDER'));
    form.form.patchValue({ repeatPassword: 'Other1xx' });
    form.save();
    form.form.patchValue({ password: 'weak', repeatPassword: 'weak' });
    form.save();
    expect(users.createUser).not.toHaveBeenCalled();
  });

  it('updates without a password and sends each role once', () => {
    const { form } = open(STAFF);
    expect(form.form.get('store').disabled).toBeTrue();
    form.save();
    const [id, body, store] = users.updateUser.calls.mostRecent().args;
    expect([id, store]).toEqual([5, 'citycare']);
    expect('password' in body).toBeFalse();
    expect(body.groups).toEqual([{ id: 6, name: 'ADMIN_ORDER' }]);
    expect(body.active).toBeFalse();
  });

  it('lets a platform admin move another user, but nobody themselves', () => {
    expect(open(STAFF, { isSuperadmin: true }).form.form.get('store').enabled).toBeTrue();
    TestBed.resetTestingModule();
    users.getUserId.and.returnValue('5');
    const own = open(STAFF, { isSuperadmin: true }).form;
    expect(own.form.get('store').disabled).toBeTrue();
    expect(own.form.get('active').disabled).toBeTrue();
    expect(own.roles.every(role => role.disabled)).toBeTrue();
  });

  it('shows store staff their own roles when the lists are refused', () => {
    config.getListOfGroups.and.returnValue(throwError(() => new Error('401')));
    stores.getListOfMerchantStoreNames.and.returnValue(throwError(() => new Error('401')));
    users.getUserId.and.returnValue('5');
    const { form, el } = open(STAFF, { isAdminOrder: true });
    expect(form.roles.map(role => role.name)).toEqual(['ADMIN_ORDER']);
    expect(form.rolesFailed).toBeFalse();
    expect((el.querySelector('#user-store') as HTMLSelectElement).value).toBe('citycare');
  });

  it('says when the roles could not be read, and reads them again', () => {
    config.getListOfGroups.and.returnValue(throwError(() => new Error('401')));
    const { form, el, fixture } = open(undefined);
    expect(el.querySelector('ngx-error-state')).toBeTruthy();
    fillNew(form);
    config.getListOfGroups.and.returnValue(of([{ id: 6, name: 'ADMIN_ORDER', type: 'ADMIN' }]));
    form.load();
    fixture.detectChanges();
    expect(el.querySelector('ngx-error-state')).toBeNull();
    expect(form.roles.length).toBe(1);
    expect(form.form.value.firstName).toBe('A');
  });

  it('is read-only for a platform admin opened by somebody else', () => {
    const { el } = open({ ...STAFF, groups: [{ id: 1, name: 'SUPERADMIN' }] });
    expect(el.querySelector('button[type=submit]')).toBeNull();
    expect((el.querySelector('#user-first') as HTMLInputElement).disabled).toBeTrue();
  });

  it('does not save an email that is taken', () => {
    users.checkIfUserExist.and.returnValue(of({ exists: true }));
    const { form } = open(STAFF);
    form.form.get('emailAddress').setValue('other@city.test');
    form.checkEmail();
    form.save();
    expect(form.emailTaken).toBeTrue();
    expect(users.updateUser).not.toHaveBeenCalled();
  });
});
