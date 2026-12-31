import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of } from 'rxjs';
import { AuthService } from './auth.service';
import { TokenService } from './token.service';
import { CrudService } from '../../shared/services/crud.service';
import { CurrentStoreService } from '../../shared/services/current-store.service';
import { UserService } from '../../shared/services/user.service';
import { ERP_BRANCH_KEY } from '../../shared/interceptors/erp-branch.interceptor';

describe('AuthService availability checks', () => {
  let service: AuthService;
  let crud: jasmine.SpyObj<CrudService>;
  let currentStore: jasmine.SpyObj<CurrentStoreService>;

  beforeEach(() => {
    crud = jasmine.createSpyObj('CrudService', ['get', 'post']);
    crud.get.and.returnValue(of({ exists: false }));
    currentStore = jasmine.createSpyObj('CurrentStoreService', ['reset']);
    TestBed.configureTestingModule({
      providers: [
        AuthService,
        { provide: CrudService, useValue: crud },
        { provide: CurrentStoreService, useValue: currentStore },
        { provide: TokenService, useValue: { destroyToken: () => { } } },
        { provide: UserService, useValue: { destroyUserId: () => { } } },
        { provide: Router, useValue: { navigate: () => { } } },
      ],
    });
    service = TestBed.inject(AuthService);
  });

  afterEach(() => localStorage.removeItem(ERP_BRANCH_KEY));

  it('checks the store code against /v1/store/unique', () => {
    service.checkIfStoreExist('abc').subscribe();
    expect(crud.get).toHaveBeenCalledWith('/v1/store/unique', { code: 'abc' });
  });

  it('forgets the store a platform admin looked at when they sign out', () => {
    sessionStorage.setItem('chosenStore', 'citycare');
    service.logout();
    expect(sessionStorage.getItem('chosenStore')).toBeNull();
  });

  it('forgets the store that was read, so the next user does not see it', () => {
    service.logout();
    expect(currentStore.reset).toHaveBeenCalledTimes(1);
  });

  it('forgets the ERP branch on sign-out, so the next user is not refused for it', () => {
    localStorage.setItem(ERP_BRANCH_KEY, '7');
    service.logout();
    expect(localStorage.getItem(ERP_BRANCH_KEY)).toBeNull();
  });

  it('checks the email against /v1/store/signup/email/unique', () => {
    service.checkIfEmailExist('a@b.com').subscribe();
    expect(crud.get).toHaveBeenCalledWith('/v1/store/signup/email/unique', { email: 'a@b.com' });
  });
});
