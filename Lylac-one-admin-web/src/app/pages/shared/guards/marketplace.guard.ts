import { Injectable } from '@angular/core';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree } from '@angular/router';

import { StorageService } from '../services/storage.service';
import { environment } from '../../../../environments/environment';
import { SecurityService } from '../../shared/services/security.service';

@Injectable({
  providedIn: 'root',
})
export class MarketplaceGuard  {

  mode = environment.mode;

  constructor(
    private router: Router,
    private storageService: StorageService,
    private securityService: SecurityService,
  ) {
  }

  canActivate(route: ActivatedRouteSnapshot, state: RouterStateSnapshot):
    boolean | UrlTree {

      // do not show environment (mode) is marketplace and user not superamdin
      if('MARKETPLACE' === this.mode) {
        if(this.securityService.isSuperAdmin()) {
          return true;
        }
      } else {//B2C
        if(this.securityService.isAnAdmin()) {
          return true;
        }
     }

    return this.router.parseUrl('/pages/home');

  }
}
