import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of, throwError } from 'rxjs';

import { adminTestingModule, signOutTestAdmin } from '../../../../testing/admin-testing';
import { UserService } from '../../shared/services/user.service';
import { AuthService } from '../services/auth.service';
import { LoginComponent } from './login.component';

describe('LoginComponent', () => {
  let auth: jasmine.SpyObj<AuthService>;
  let component: LoginComponent;
  let navigate: jasmine.Spy;

  beforeEach(() => {
    auth = jasmine.createSpyObj('AuthService', ['login', 'logout']);
    TestBed.configureTestingModule(adminTestingModule(LoginComponent, {
      providers: [{ provide: AuthService, useValue: auth }],
    }));
    component = TestBed.createComponent(LoginComponent).componentInstance;
    navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    component.ngOnInit();
  });

  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('does not call the API without an e-mail address and password', () => {
    component.form.setValue({ username: 'not-an-address', password: '' });
    component.onSubmit();
    expect(auth.login).not.toHaveBeenCalled();
  });

  it('keeps the store and roles of the signed-in admin and opens the admin', () => {
    auth.login.and.returnValue(of({ token: 't', id: 7 }));
    spyOn(TestBed.inject(UserService), 'getUserProfile')
      .and.returnValue(of({ merchant: 'CITYCARE', groups: [{ name: 'ADMIN' }] }));
    component.form.setValue({ username: 'owner@citycare.test', password: 'secret' });
    component.onSubmit();

    expect(localStorage.getItem('merchant')).toBe('CITYCARE');
    expect(JSON.parse(localStorage.getItem('roles')).isAdmin).toBeTrue();
    expect(navigate).toHaveBeenCalledWith(['pages']);
    expect(component.loading).toBeFalse();
  });

  it('stays on the page with a message when sign-in is refused', () => {
    auth.login.and.returnValue(throwError(() => ({ status: 401 })));
    component.form.setValue({ username: 'owner@citycare.test', password: 'wrong' });
    component.onSubmit();

    expect(component.errorMessage).toBe('LOGIN.INVALID_DATA');
    expect(component.loading).toBeFalse();
    expect(navigate).not.toHaveBeenCalled();
  });
});
