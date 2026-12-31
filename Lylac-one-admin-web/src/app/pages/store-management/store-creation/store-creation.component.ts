import { Component, ViewChild } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, of } from 'rxjs';

import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { StoreFormComponent } from '../store-form/store-form.component';

/**
 * Opens a pharmacy on the platform. A store without a user cannot be run by its owner, so the page offers
 * the user form next; the store's own page shows what else is left to set up.
 */
@Component({
  selector: 'ngx-store-creation',
  template: `
    <ngx-page-header [heading]="'COMPONENTS.CREATE_STORE' | translate" [text]="'STORES.CREATE_TEXT' | translate"
      backLink="/pages/store-management/stores-list" [backLabel]="'NAV.STORES' | translate"></ngx-page-header>
    <ngx-store-form (saved)="open($event)"></ngx-store-form>
  `,
  standalone: false,
})
export class StoreCreationComponent {
  @ViewChild(StoreFormComponent) form: StoreFormComponent;

  constructor(private router: Router, private confirm: ConfirmService) { }

  open(code: string) {
    this.confirm.ask({
      heading: 'STORES.OWNER', text: 'STORES.OWNER_TEXT', confirm: 'STORES.OWNER_CREATE', cancel: 'STORES.OWNER_LATER',
    }).subscribe(create => {
      if (create) {
        this.router.navigate(['/pages/user-management/create-user'], { queryParams: { store: code } });
      } else {
        this.router.navigate(['/pages/store-management/store', code]);
      }
    });
  }

  /** Asked by the router before it leaves this page. */
  canDeactivate(): Observable<boolean> {
    return this.form ? this.form.canLeave() : of(true);
  }
}
