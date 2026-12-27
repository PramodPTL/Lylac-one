import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { UserService } from '../../shared/services/user.service';
import { ChangePasswordComponent } from './change-password.component';

describe('ChangePasswordComponent', () => {
  let users: jasmine.SpyObj<UserService>;

  const open = () => {
    signInTestAdmin();
    TestBed.configureTestingModule(adminTestingModule(ChangePasswordComponent, {
      providers: [
        { provide: UserService, useValue: users },
        { provide: ToastrService, useValue: jasmine.createSpyObj('ToastrService', ['success', 'error']) },
      ],
    }));
    const fixture = TestBed.createComponent(ChangePasswordComponent);
    fixture.detectChanges();
    return { page: fixture.componentInstance, fixture };
  };

  beforeEach(() => users = jasmine.createSpyObj('UserService', { updatePassword: of(null), getUserId: '4' }));
  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('sends both passwords and goes back to the profile', () => {
    const { page } = open();
    const go = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    page.form.setValue({ password: 'Old1pass', newPassword: 'New1pass', confirmNewPassword: 'New1pass' });
    page.save();

    expect(users.updatePassword).toHaveBeenCalledWith('4', { password: 'Old1pass', changePassword: 'New1pass' });
    expect(go).toHaveBeenCalledWith(['/pages/user-management/profile']);
  });

  it('sends nothing while the new password is weak or repeated wrongly', () => {
    const { page } = open();
    page.form.setValue({ password: 'x', newPassword: 'weak', confirmNewPassword: 'weak' });
    page.save();
    page.form.setValue({ password: 'x', newPassword: 'New1pass', confirmNewPassword: 'New2pass' });
    page.save();

    expect(users.updatePassword).not.toHaveBeenCalled();
  });

  it('says that the current password is wrong, but not when the server failed', () => {
    const { page } = open();
    page.form.setValue({ password: 'x', newPassword: 'New1pass', confirmNewPassword: 'New1pass' });
    users.updatePassword.and.returnValue(throwError(() => ({ status: 400 })));
    page.save();
    expect(page.refused).toBeTrue();

    users.updatePassword.and.returnValue(throwError(() => ({ status: 500 })));
    page.save();
    expect(page.refused).toBeFalse();
  });
});
