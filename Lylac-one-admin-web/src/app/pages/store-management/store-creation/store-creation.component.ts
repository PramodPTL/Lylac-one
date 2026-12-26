import { Component, ViewChild } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, of } from 'rxjs';

import { StoreFormComponent } from '../store-form/store-form.component';

/** Opens a pharmacy on the platform. Afterwards its own page shows what is left to set up. */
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

  constructor(private router: Router) { }

  open(code: string) {
    this.router.navigate(['/pages/store-management/store', code]);
  }

  /** Asked by the router before it leaves this page. */
  canDeactivate(): Observable<boolean> {
    return this.form ? this.form.canLeave() : of(true);
  }
}
