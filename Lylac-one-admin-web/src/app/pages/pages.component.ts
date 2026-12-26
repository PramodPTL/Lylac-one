import { Component, OnDestroy } from '@angular/core';

import { platformMenu, storeMenu } from './pages-menu';
import { TranslateService } from '@ngx-translate/core';
import { ConnectionStatusService } from './shared/services/connection-status.service';
import { ToastrService } from 'ngx-toastr';
import { NavigationEnd, Router } from '@angular/router';
import { Subscription } from 'rxjs';
import { filter } from 'rxjs/operators';
import { applyErpAccess, erpMenuItems } from './erp/erp-menu';
import { ErpService } from './erp/services/erp.service';
import { SecurityService } from './shared/services/security.service';
import { StorefrontFeaturesService } from './shared/services/storefront-features.service';
import { StorefrontFeatures } from './shared/services/storefront-features';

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
    private toastr: ToastrService,
    private router: Router,
    private erp: ErpService,
    private storefrontFeatures: StorefrontFeaturesService,
    private security: SecurityService,
  ) {
    this.menu = this.security.isSuperAdmin() ? platformMenu() : storeMenu(localStorage.getItem('merchant'));
    this.translateMenu(this.menu);
    this.checkAccess(this.menu);
    this.subs.add(this.storefrontFeatures.features().subscribe(f => this.checkAccess(this.menu, f)));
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

  /** Hides what the admin's roles do not cover, and features switched off (until known, hidden). */
  checkAccess(menu, features?: StorefrontFeatures) {
    menu.forEach(el => {
      el.hidden = (el.guards && !el.guards.some((guard) => guard()))
        || (!!el.storefrontFeature && !(features && features[el.storefrontFeature]));

      if (!el.hidden && el.children?.length) {
        this.checkAccess(el.children, features);
        // a group with nothing left to open would be a dead entry
        el.hidden = el.children.every(child => child.hidden);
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

  /**
   * The full error page is only for a server that cannot be reached when the admin starts. A later
   * outage is reported in place, so the screen being worked on is kept.
   */
  checkConnection() {
    let reached = false;
    let warned = false;
    this.subs.add(this.connectionStatusService.getStatusConnection().subscribe(res => {
      if (res.status === 'UP') {
        reached = true;
        warned = false;
      } else if (!reached) {
        this.router.navigate(['/errorPage']);
      } else if (!warned) {
        warned = true;
        this.toastr.warning(this.translate.instant('COMMON.NETWORK_ERROR'));
      }
    }));
  }

}
