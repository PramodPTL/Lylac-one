import { Injectable } from '@angular/core';

import { heldRoles } from '../utils/held-roles';

@Injectable({
  providedIn: 'root',
})
export class SecurityService {

  constructor() { }

  isSuperAdmin(): boolean {
    return !!heldRoles().isSuperadmin;
  }

  isRetailAdmin(): boolean {
    //console.log(JSON.stringify(localStorage.getItem('roles')));
    if(
      heldRoles().isSuperadmin || heldRoles().isAdminRetail
    ) {
      return true;
    } else  {
      return false;
    }
  }

  hasRetailAdminRole(): boolean {
    //console.log(JSON.stringify(localStorage.getItem('roles')));
    if(
      heldRoles().isAdminRetail
    ) {
      return true;
    } else  {
      return false;
    }
  }

  hasAdminRole(): boolean {
    //console.log(JSON.stringify(localStorage.getItem('roles')));
    if(
      heldRoles().isAdmin
    ) {
      return true;
    } else  {
      return false;
    }
  }

  editAdctions(): [] {
    return null;
  }

  /**
   * Superadmin
   * Admin
   * Retail admin
   */
  isAnAdmin(): boolean {
    //console.log(JSON.parse(localStorage.getItem('roles')));
    if(
      heldRoles().isSuperadmin ||
      heldRoles().isAdmin ||
      heldRoles().isAdminRetail
    ) {
      return true;
    } else  {
      return false;
    }
  }
}
