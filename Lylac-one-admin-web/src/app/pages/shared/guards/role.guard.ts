import { Injectable } from '@angular/core';
import { ActivatedRouteSnapshot, Router, UrlTree } from '@angular/router';

/** These roles may open every part of the admin. */
const ADMIN_ROLES = ['isSuperadmin', 'isAdmin', 'isAdminRetail'];

/**
 * Lets in the admins and the roles the route names in `data.roles`, matching who may write there
 * (ADR 0040, PrivateWriteRoles). It only shapes the screens: the API makes the real decision.
 */
@Injectable({
  providedIn: 'root',
})
export class RoleGuard {
  constructor(private router: Router) {
  }

  canActivate(route: ActivatedRouteSnapshot): boolean | UrlTree {
    const held = JSON.parse(localStorage.getItem('roles') || '{}');
    const allowed = [...ADMIN_ROLES, ...(route.data?.['roles'] || [])].some(role => held[role]);
    return allowed || this.router.parseUrl('/pages/home');
  }
}
