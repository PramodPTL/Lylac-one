import { Injectable } from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';
import { defer, Observable } from 'rxjs';
import { distinctUntilChanged, filter, map, startWith } from 'rxjs/operators';

/** Names of the two browser tabs, so that each finds the other again. */
export const STORE_TAB = 'lylac-store-admin';
export const ERP_TAB = 'lylac-erp';

/** The pharmacy ERP is a product of its own: own tab, own side menu. The rest is the store admin. */
@Injectable({ providedIn: 'root' })
export class WorkspaceService {
  /** True while an ERP screen is open. The platform admin's books belong to the platform admin. */
  readonly erp$: Observable<boolean> = defer(() => this.router.events.pipe(
    filter((e): e is NavigationEnd => e instanceof NavigationEnd),
    map(e => e.urlAfterRedirects),
    startWith(this.router.url),
    map(url => /^\/pages\/erp(?!\/platform)/.test(url)),
    distinctUntilChanged(),
  ));

  constructor(private router: Router) { }

  /**
   * Shows the other workspace's tab as it was left, so an unfinished sale is not lost; opens the
   * link there when the tab is new or signed out. Ctrl, Shift and a blocked tab are left to the browser.
   */
  open(event: MouseEvent) {
    const link = event.currentTarget as HTMLAnchorElement;
    if (event.ctrlKey || event.metaKey || event.shiftKey) {
      return;
    }
    const tab = window.open('', link.target);
    if (!tab) {
      return;
    }
    event.preventDefault();
    if (!tab.location.hash.startsWith('#/pages')) {
      tab.location.href = link.href;
    }
    tab.focus();
  }
}
