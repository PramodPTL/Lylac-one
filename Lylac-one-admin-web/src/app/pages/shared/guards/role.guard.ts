import { Injectable } from '@angular/core';
import { ActivatedRouteSnapshot, Router, UrlTree } from '@angular/router';

import { heldRoles } from '../utils/held-roles';

/** These roles may open every part of the admin. */
const ADMIN_ROLES = ['isSuperadmin', 'isAdmin', 'isAdminRetail'];

/**
 * Lets in the admins and the roles the route names in `data.roles`, matching who may write there
 * (ADR 0040, PrivateWriteRoles). `data.only` names the roles of a route the other admins may not open
 * either, such as the platform's own. It only shapes the screens: the API makes the real decision.
 */
@Injectable({
  providedIn: 'root',
})
export class RoleGuard {
  constructor(private router: Router) {
  }

  canActivate(route: ActivatedRouteSnapshot): boolean | UrlTree {
    const held = heldRoles();
    const admitted: string[] = route.data?.['only'] || [...ADMIN_ROLES, ...(route.data?.['roles'] || [])];
    return admitted.some(role => held[role]) || this.router.parseUrl('/pages/home');
  }
}
