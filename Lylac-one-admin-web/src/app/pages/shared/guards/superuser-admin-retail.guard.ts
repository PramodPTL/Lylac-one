import { Injectable } from '@angular/core';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree } from '@angular/router';

import { heldRoles } from '../utils/held-roles';

@Injectable({
  providedIn: 'root',
})
export class SuperuserAdminRetailGuard  {

  constructor(
    private router: Router,
  ) {
  }

  canActivate(route: ActivatedRouteSnapshot, state: RouterStateSnapshot):
    boolean | UrlTree {

    const roles = heldRoles();
    if (roles.isSuperadmin || roles.isAdmin || roles.isAdminRetail) {
      return true;
    }

    return this.router.parseUrl('/pages/home');
  }
}
