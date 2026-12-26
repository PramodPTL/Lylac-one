import { Component, OnInit, ViewChild } from '@angular/core';
import { Observable, of } from 'rxjs';

import { UserService } from '../../shared/services/user.service';
import { UserFormComponent } from '../user-form/user-form.component';

/** Your own account. Store and roles are shown but changed by somebody else. */
@Component({
  selector: 'ngx-user-profile',
  template: `
    <ngx-page-header [heading]="'COMPONENTS.MY_PROFILE' | translate" [text]="user?.emailAddress">
      <a nbButton status="basic" routerLink="/pages/user-management/change-password">
        {{ 'COMPONENTS.CHANGE_PASSWORD' | translate }}</a>
    </ngx-page-header>
    <ngx-error-state *ngIf="failed" [heading]="'USERS.LOAD_FAILED' | translate" (retry)="load()"></ngx-error-state>
    <ngx-skeleton *ngIf="loading && !user" [rows]="6"></ngx-skeleton>
    <ngx-user-form *ngIf="user && !failed" [user]="user" (saved)="load()"></ngx-user-form>
  `,
  standalone: false,
})
export class UserProfileComponent implements OnInit {
  @ViewChild(UserFormComponent) form: UserFormComponent;

  user: any;
  loading = true;
  failed = false;

  constructor(private userService: UserService) { }

  ngOnInit() {
    this.load();
  }

  load() {
    this.loading = true;
    this.failed = false;
    this.userService.getUserProfile().subscribe({
      next: user => {
        this.user = user;
        this.loading = false;
      },
      error: () => {
        this.failed = true;
        this.loading = false;
      },
    });
  }

  /** Asked by the router before it leaves this page. */
  canDeactivate(): Observable<boolean> {
    return this.form ? this.form.canLeave() : of(true);
  }
}
