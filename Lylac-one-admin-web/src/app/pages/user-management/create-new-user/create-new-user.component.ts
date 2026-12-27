import { Component, ViewChild } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { Observable, of } from 'rxjs';

import { UserFormComponent } from '../user-form/user-form.component';

@Component({
  selector: 'ngx-create-new-user',
  template: `
    <ngx-page-header [heading]="'COMPONENTS.CREATE_USER' | translate" backLink="/pages/user-management/users"
      [backParams]="store ? { store: store } : null" [backLabel]="'COMPONENTS.USERS' | translate"></ngx-page-header>
    <ngx-user-form [store]="store" (saved)="toList($event)"></ngx-user-form>
  `,
  standalone: false,
})
export class CreateNewUserComponent {
  @ViewChild(UserFormComponent) form: UserFormComponent;

  /** The store the list was showing (platform admin). */
  readonly store = this.route.snapshot.queryParamMap.get('store') || undefined;

  constructor(private route: ActivatedRoute, private router: Router) { }

  toList(store: string) {
    this.router.navigate(['/pages/user-management/users'], { queryParams: { store } });
  }

  /** Asked by the router before it leaves this page. */
  canDeactivate(): Observable<boolean> {
    return this.form ? this.form.canLeave() : of(true);
  }
}
