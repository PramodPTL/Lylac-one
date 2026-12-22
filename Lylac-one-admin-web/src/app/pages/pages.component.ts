import { Component, OnDestroy } from '@angular/core';

import { MENU_ITEMS } from './pages-menu';
import { TranslateService } from '@ngx-translate/core';
import { ConnectionStatusService } from './shared/services/connection-status.service';
import { NbToastRef, NbToastrService } from '@nebular/theme';
import { NavigationEnd, Router } from '@angular/router';
import { Subscription } from 'rxjs';
import { filter } from 'rxjs/operators';
import { applyErpAccess, erpMenuItems } from './erp/erp-menu';
import { ErpService } from './erp/services/erp.service';

@Component({
    selector: 'ngx-pages',
    styleUrls: ['pages.component.scss'],
    template: `
    <ngx-sample-layout>
      <nb-menu *ngIf="!erpMode" [items]="menu"></nb-menu>
      <nb-menu *ngIf="erpMode" [items]="erpMenu"></nb-menu>
      <router-outlet></router-outlet>
    </ngx-sample-layout>
  `,
    standalone: false,
})
export class PagesComponent implements OnDestroy {
  menu;
  readonly erpMenu = erpMenuItems();
  erpMode = false;
  private subs = new Subscription();

  constructor(
    private translate: TranslateService,
    private connectionStatusService: ConnectionStatusService,
    private toastrService: NbToastrService,
    private router: Router,
    private erp: ErpService,
  ) {
    this.menu = MENU_ITEMS;
    this.translateMenu(this.menu);
    this.checkAccess(this.menu);
    this.checkConnection();
    this.translateMenu(this.erpMenu);
    this.translate.onLangChange.subscribe((lang) => {
      this.translateMenu(this.menu);
      this.translateMenu(this.erpMenu);
    });
    this.subs.add(this.erp.context$.subscribe(() => applyErpAccess(this.erpMenu, this.erp)));
    this.setMode(this.router.url);
    this.subs.add(this.router.events
      .pipe(filter((e): e is NavigationEnd => e instanceof NavigationEnd))
      .subscribe(e => this.setMode(e.urlAfterRedirects)));
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  /** The platform admin's ERP screen stays in the store admin menu. */
  private setMode(url: string) {
    this.erpMode = url.startsWith('/pages/erp') && !url.startsWith('/pages/erp/platform');
  }

  checkAccess(menu) {
    menu.forEach(el => {
      el.hidden = el.guards && !el.guards.some((guard) => guard());

      if (!el.hidden) {
        if (el.children && el.children.length) {
          this.checkAccess(el.children);
        }
      }
    });
  }

  translateMenu(array) {
    array.forEach((el, index) => {
      el.title = this.translate.instant(el.key);
      if (el.children) {
        this.translateMenu(el.children);
      }
    });
  }

  checkConnection() {

    this.connectionStatusService.getStatusConnection().subscribe(res => {
      let toast: NbToastRef = null;
      console.log(res);
      if (res.status !== 'UP') {
        this.router.navigate(['/errorPage']);
        // toast = this.toastrService.show(status, `The connection to the server has been lost.`, { status: 'danger', duration: 0, preventDuplicates: true });
      } else {
        if (toast) {
          toast.close();
        }
      }
    });
  }

}
