import { Injectable } from '@angular/core';

import { Observable } from 'rxjs';
import { TokenService } from './token.service';
import { CrudService } from '../../shared/services/crud.service';
import { ChosenStoreService } from '../../shared/services/chosen-store.service';
import { CurrentStoreService } from '../../shared/services/current-store.service';
import { UserService } from '../../shared/services/user.service';
import { ERP_BRANCH_KEY } from '../../shared/interceptors/erp-branch.interceptor';
import { Router } from '@angular/router';

interface CheckIfStoreExistParams {
  code: string;
}

interface ResetPasswordParams {
  password: string;
  repeatPassword: string;
}

@Injectable({
  providedIn: 'root',
})
export class AuthService {
  constructor(
    private tokenService: TokenService,
    private crudService: CrudService,
    private userService: UserService,
    private router: Router,
    private chosenStore: ChosenStoreService,
    private currentStore: CurrentStoreService,
  ) {}

  login(username: string, password: string): Observable<any> {
    return this.crudService.post('/v1/private/login', { username, password });
  }

  logout() {
    this.tokenService.destroyToken();
    this.userService.destroyUserId();
    this.userService.roles = {
      canAccessToOrder: false,
      isSuperadmin: false,
      isAdmin: false,
      isAdminCatalogue: false,
      isAdminStore: false,
      isAdminOrder: false,
      isAdminContent: false,
      isCustomer: false,
      isAdminRetail: false,
    };
    localStorage.removeItem('roles');
    localStorage.removeItem('merchant');
    localStorage.removeItem(ERP_BRANCH_KEY);
    this.chosenStore.forget();
    this.currentStore.reset();
    this.router.navigate(['auth']);
  }

  refresh(): Observable<any> {
    return this.crudService.get('/v1/auth/refresh');
  }

  forgot(username: string, returnUrl: string): Observable<any> {
    return this.crudService.post('/v1/user/password/reset/request', {
      username,
      returnUrl,
    });
  }
  validateResetToken(store: string, token: string): Observable<any> {
    return this.crudService.get(`/v1/user/${store}/reset/${token}`);
  }
  resetPassword(store: string, token: string, param): Observable<any> {
    return this.crudService.post(`/v1/user/${store}/password/${token}`, param);
  }
  checkIfStoreExist(code: string): Observable<any> {
    const params: CheckIfStoreExistParams = {
      code,
    };
    return this.crudService.get(`/v1/store/unique`, params);
  }
  checkIfEmailExist(email: string): Observable<any> {
    return this.crudService.get(`/v1/store/signup/email/unique`, {
      email,
    });
  }
}
