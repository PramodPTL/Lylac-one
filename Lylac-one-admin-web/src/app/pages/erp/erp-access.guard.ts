import { Injectable } from '@angular/core';
import { ActivatedRouteSnapshot, Router, UrlTree } from '@angular/router';
import { Observable, of } from 'rxjs';
import { catchError, map } from 'rxjs/operators';

import { erpMenuItems, opensErpItem } from './erp-menu';
import { ErpService } from './services/erp.service';

/**
 * An ERP screen opens by its address only when the ERP menu offers it (erp-menu.ts). Anything else goes
 * to the ERP dashboard, which is open to all: it activates the ERP, or says that there is no access.
 * It only shapes the screens: the API checks the business, branch, plan and permission on every call.
 */
@Injectable({
  providedIn: 'root',
})
export class ErpAccessGuard {
  constructor(private router: Router, private erp: ErpService) { }

  canActivateChild(route: ActivatedRouteSnapshot): boolean | UrlTree | Observable<boolean | UrlTree> {
    const item = erpMenuItems().find(i => i.link === `/pages/erp/${route.routeConfig?.path}`);
    if (item?.entry) {
      return true;
    }
    const dashboard = this.router.parseUrl('/pages/erp/dashboard');
    const answer = () => !!item && opensErpItem(item, this.erp) || dashboard;
    // opened from a link or a reload, the context is not there yet
    return this.erp.context$.value
      ? answer()
      : this.erp.loadContext().pipe(map(answer), catchError(() => of(dashboard)));
  }
}
