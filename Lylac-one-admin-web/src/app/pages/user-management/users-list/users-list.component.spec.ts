import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { ToastrService } from 'ngx-toastr';
import { BehaviorSubject, of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { UserService } from '../../shared/services/user.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { UsersListComponent } from './users-list.component';

describe('UsersListComponent', () => {
  let users: jasmine.SpyObj<UserService>;
  let confirm: jasmine.SpyObj<ConfirmService>;
  const asha = () => ({
    id: 5, firstName: 'Asha', lastName: 'Rao', active: true, merchant: 'S', groups: [{ id: 6, name: 'ADMIN_ORDER' }],
  });

  const open = (query: Record<string, string> = {}, roles: Record<string, boolean> = { isAdmin: true }) => {
    signInTestAdmin(roles);
    TestBed.configureTestingModule(adminTestingModule(UsersListComponent, {
      providers: [
        { provide: UserService, useValue: users },
        { provide: ConfirmService, useValue: confirm },
        { provide: ToastrService, useValue: jasmine.createSpyObj('ToastrService', ['success', 'error']) },
        { provide: ActivatedRoute, useValue: { queryParamMap: new BehaviorSubject(convertToParamMap(query)) } },
      ],
    }));
    const fixture = TestBed.createComponent(UsersListComponent);
    fixture.detectChanges();
    return fixture.componentInstance;
  };

  beforeEach(() => {
    users = jasmine.createSpyObj('UserService', ['getUsersList', 'getUserId', 'updateUserEnabled']);
    users.getUsersList.and.callFake(() => of({ recordsTotal: 1, data: [asha()] }));
    users.getUserId.and.returnValue('1');
    users.updateUserEnabled.and.returnValue(of(null));
    confirm = jasmine.createSpyObj('ConfirmService', ['ask']);
    confirm.ask.and.returnValue(of(true));
  });

  afterEach(signOutTestAdmin);

  it('lists the store in the address for the platform admin only', () => {
    open({ store: 'other', q: 'asha', page: '2' }, { isSuperadmin: true });
    expect(users.getUsersList)
      .toHaveBeenCalledWith('other', { store: 'other', count: 20, page: 1, emailAddress: 'asha' });
    TestBed.resetTestingModule();
    open({ store: 'other' });
    expect(users.getUsersList.calls.mostRecent().args[0]).toBe('TEST_STORE');
  });

  it('asks before it stops somebody\'s access', () => {
    const list = open();
    confirm.ask.and.returnValue(of(false));
    list.setActive(list.users[0], false);
    expect(users.updateUserEnabled).not.toHaveBeenCalled();
    confirm.ask.and.returnValue(of(true));
    list.setActive(list.users[0], false);
    expect(users.updateUserEnabled.calls.mostRecent().args[0])
      .toEqual(jasmine.objectContaining({ id: 5, active: false }));
    expect(list.users[0].active).toBeFalse();
  });

  it('leaves the switch as it was when the API refuses', () => {
    users.updateUserEnabled.and.returnValue(throwError(() => new Error('403')));
    const list = open();
    list.setActive(list.users[0], false);
    expect(list.users[0].active).toBeTrue();
    expect(list.saving.size).toBe(0);
  });

  it('has no switch for yourself, nor for a platform admin in a store\'s list', () => {
    const list = open();
    expect(list.canSwitch({ id: 1, groups: [] })).toBeFalse();
    expect(list.canSwitch({ id: 9, groups: [{ name: 'SUPERADMIN' }] })).toBeFalse();
    expect(list.canSwitch(asha())).toBeTrue();
  });
});
