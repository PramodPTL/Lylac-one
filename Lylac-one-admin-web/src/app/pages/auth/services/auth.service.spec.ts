import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of } from 'rxjs';
import { AuthService } from './auth.service';
import { TokenService } from './token.service';
import { CrudService } from '../../shared/services/crud.service';
import { UserService } from '../../shared/services/user.service';

describe('AuthService availability checks', () => {
  let service: AuthService;
  let crud: jasmine.SpyObj<CrudService>;

  beforeEach(() => {
    crud = jasmine.createSpyObj('CrudService', ['get', 'post']);
    crud.get.and.returnValue(of({ exists: false }));
    TestBed.configureTestingModule({
      providers: [
        AuthService,
        { provide: CrudService, useValue: crud },
        { provide: TokenService, useValue: { destroyToken: () => { } } },
        { provide: UserService, useValue: { destroyUserId: () => { } } },
        { provide: Router, useValue: { navigate: () => { } } },
      ],
    });
    service = TestBed.inject(AuthService);
  });

  it('checks the store code against /v1/store/unique', () => {
    service.checkIfStoreExist('abc').subscribe();
    expect(crud.get).toHaveBeenCalledWith('/v1/store/unique', { code: 'abc' });
  });

  it('forgets the store a platform admin looked at when they sign out', () => {
    sessionStorage.setItem('chosenStore', 'citycare');
    service.logout();
    expect(sessionStorage.getItem('chosenStore')).toBeNull();
  });

  it('checks the email against /v1/store/signup/email/unique', () => {
    service.checkIfEmailExist('a@b.com').subscribe();
    expect(crud.get).toHaveBeenCalledWith('/v1/store/signup/email/unique', { email: 'a@b.com' });
  });
});
