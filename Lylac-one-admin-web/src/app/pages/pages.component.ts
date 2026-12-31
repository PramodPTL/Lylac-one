import { Component, HostListener, OnDestroy } from '@angular/core';
import { NbDialogService } from '@nebular/theme';

import { CommandPaletteComponent } from './command-palette/command-palette.component';
import { menuEntries } from './command-palette/palette-entries';
import { platformMenu, storeMenu } from './pages-menu';
import { TranslateService } from '@ngx-translate/core';
import { ConnectionStatusService } from './shared/services/connection-status.service';
import { ToastrService } from 'ngx-toastr';
import { Router } from '@angular/router';
import { Subscription } from 'rxjs';
import { applyErpAccess, erpMenuItems } from './erp/erp-menu';
import { CommandPaletteService } from './shared/services/command-palette.service';
import { ErpService } from './erp/services/erp.service';
import { SecurityService } from './shared/services/security.service';
import { StorefrontFeaturesService } from './shared/services/storefront-features.service';
import { StorefrontFeatures } from './shared/services/storefront-features';
import { ERP_TAB, STORE_TAB, WorkspaceService } from './shared/services/workspace.service';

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
    private dialogs: NbDialogService,
    palette: CommandPaletteService,
    workspace: WorkspaceService,
  ) {
    // left over from whoever was signed in before in this tab
    this.erp.context$.next(null);
    this.menu = this.security.isSuperAdmin() ? platformMenu() : storeMenu(localStorage.getItem('merchant'));
    this.translateMenu(this.menu);
    this.translateMenu(this.erpMenu);
    this.checkAccess(this.menu);
    this.subs.add(this.storefrontFeatures.features().subscribe(f => this.checkAccess(this.menu, f)));
    this.subs.add(this.erp.context$.subscribe(() => applyErpAccess(this.erpMenu, this.erp)));
    this.subs.add(workspace.erp$.subscribe(open => {
      this.erpMode = open;
      window.name = open ? ERP_TAB : STORE_TAB;
    }));
    if (!this.security.isSuperAdmin()) {
      // staff without the ERP get "not found" here, and no ERP button in the header
      this.subs.add(this.erp.loadContext().subscribe({ error: () => { } }));
    }
    this.subs.add(palette.asked$.subscribe(() => this.openPalette()));
    this.checkConnection();
    this.subs.add(this.translate.onLangChange.subscribe((lang) => {
      this.translateMenu(this.menu);
      this.translateMenu(this.erpMenu);
    }));
  }

  @HostListener('document:keydown', ['$event'])
  onKey(event: KeyboardEvent) {
    if (!(event.ctrlKey || event.metaKey) || event.key?.toLowerCase() !== 'k') {
      return;
    }
    // a rich text editor uses the same keys for a link; an open drawer or dialog comes first
    if ((event.target as HTMLElement).isContentEditable || document.querySelector('.cdk-overlay-backdrop')) {
      return;
    }
    event.preventDefault();
    this.openPalette();
  }

  openPalette() {
    const entries = menuEntries(this.erpMode ? this.erpMenu : this.menu);
    this.dialogs.open(CommandPaletteComponent, { context: { entries } });
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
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
