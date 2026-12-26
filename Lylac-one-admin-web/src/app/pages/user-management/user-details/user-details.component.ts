import { Component, OnInit, ViewChild } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { Observable, of } from 'rxjs';

import { SecurityService } from '../../shared/services/security.service';
import { UserService } from '../../shared/services/user.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { rolesOf } from '../roles';
import { UserFormComponent } from '../user-form/user-form.component';

@Component({
  selector: 'ngx-user-details',
  template: `
    <ngx-page-header [heading]="user ? user.firstName + ' ' + user.lastName : ('COMPONENTS.USER_DETAILS' | translate)"
      [text]="user?.emailAddress" backLink="/pages/user-management/users" [backParams]="store ? { store: store } : null"
      [backLabel]="'COMPONENTS.USERS' | translate">
      <button *ngIf="canDelete" type="button" nbButton ghost status="danger" (click)="remove()">
        {{ 'USERS.DELETE_CONFIRM' | translate }}</button>
    </ngx-page-header>
    <ngx-error-state *ngIf="failed" [heading]="'USERS.LOAD_FAILED' | translate" (retry)="load()"></ngx-error-state>
    <ngx-skeleton *ngIf="loading && !user" [rows]="6"></ngx-skeleton>
    <ngx-user-form *ngIf="user && !failed" [user]="user" (saved)="saved($event)"></ngx-user-form>
  `,
  standalone: false,
})
export class UserDetailsComponent implements OnInit {
  @ViewChild(UserFormComponent) form: UserFormComponent;

  user: any;
  loading = true;
  failed = false;
  /** The user's store: the API finds a user only in the store that is asked for. */
  store: string;

  private readonly isSuperAdmin = !!this.securityService.isSuperAdmin();

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private userService: UserService,
    private securityService: SecurityService,
    private confirm: ConfirmService,
    private toastr: ToastrService,
    private translate: TranslateService,
  ) { }

  /** Nobody deletes a platform admin or themselves. */
  get canDelete(): boolean {
    return !!this.user && !rolesOf(this.user).includes('SUPERADMIN')
      && this.user.id !== Number(this.userService.getUserId());
  }

  ngOnInit() {
    this.load(this.isSuperAdmin ? this.route.snapshot.queryParamMap.get('store') : undefined);
  }

  load(store = this.store) {
    this.store = store || undefined;
    this.loading = true;
    this.failed = false;
    this.userService.getUser(this.route.snapshot.paramMap.get('id'), this.store).subscribe({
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

  saved(store: string) {
    // a platform admin may have moved the user: a refresh must look in the new store
    if (this.store && store !== this.store) {
      this.router.navigate([], { relativeTo: this.route, queryParams: { store }, replaceUrl: true });
    }
    this.load(store);
  }

  remove() {
    this.confirm.ask({
      heading: 'USERS.DELETE', text: 'USERS.DELETE_TEXT', confirm: 'USERS.DELETE_CONFIRM', danger: true,
      params: { name: `${this.user.firstName} ${this.user.lastName}` },
    }).subscribe(sure => {
      if (sure) {
        this.userService.deleteUser(this.user.id, this.user.merchant).subscribe({
          next: () => {
            this.form?.markSaved();
            this.toastr.success(this.translate.instant('USER_FORM.USER_REMOVED'));
            this.router.navigate(['/pages/user-management/users'],
              { queryParams: this.store ? { store: this.store } : {} });
          },
          // the global error interceptor says why
          error: () => { },
        });
      }
    });
  }

  /** Asked by the router before it leaves this page. */
  canDeactivate(): Observable<boolean> {
    return this.form ? this.form.canLeave() : of(true);
  }
}
