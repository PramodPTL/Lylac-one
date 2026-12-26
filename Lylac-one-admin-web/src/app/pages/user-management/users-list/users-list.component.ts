import { Component, OnDestroy, OnInit } from '@angular/core';
import { ActivatedRoute, ParamMap, Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { combineLatest, of, Subject, Subscription } from 'rxjs';
import { catchError, startWith, switchMap, tap } from 'rxjs/operators';

import { SecurityService } from '../../shared/services/security.service';
import { StorageService } from '../../shared/services/storage.service';
import { UserService } from '../../shared/services/user.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { DataColumn } from '../../shared/ui/data-table/data-table.component';
import { asList } from '../../shared/utils/as-list';
import { rolesOf } from '../roles';

/** The admin users of one store. Search, page and (platform admin) store are in the address. */
@Component({
  selector: 'ngx-users-list',
  templateUrl: './users-list.component.html',
  styleUrls: ['./users-list.component.scss'],
  standalone: false,
})
export class UsersListComponent implements OnInit, OnDestroy {
  readonly perPage = 20;
  readonly isSuperAdmin = !!this.securityService.isSuperAdmin();
  readonly rolesOf = rolesOf;
  readonly columns: DataColumn[] = [
    { key: 'name', title: 'COMMON.NAME' },
    { key: 'emailAddress', title: 'COMMON.EMAIL_ADDRESS' },
    { key: 'roles', title: 'USERS.ROLES' },
    { key: 'active', title: 'USERS.MAY_SIGN_IN' },
  ];

  store: string;
  search = '';
  page = 1;
  users: any[] = [];
  total = 0;
  loading = true;
  failed = false;
  /** Users whose switch is being saved. */
  saving = new Set<number>();

  private again = new Subject<void>();
  private subs = new Subscription();

  constructor(
    private userService: UserService,
    private securityService: SecurityService,
    private storage: StorageService,
    private route: ActivatedRoute,
    private router: Router,
    private confirm: ConfirmService,
    private toastr: ToastrService,
    private translate: TranslateService,
  ) { }

  /** Only when it may not be the signed-in store (platform admin). */
  get storeParams(): { store: string } | null {
    return this.isSuperAdmin ? { store: this.store } : null;
  }

  ngOnInit() {
    this.subs.add(combineLatest([this.route.queryParamMap, this.again.pipe(startWith(null))]).pipe(
      tap(([params]) => this.read(params)),
      // a slow answer for the last search must not land in this one
      switchMap(() => this.userService.getUsersList(this.store, {
        store: this.store,
        count: this.perPage,
        page: this.page - 1,
        ...(this.search ? { emailAddress: this.search } : {}),
      }).pipe(catchError(() => of(null)))),
    ).subscribe(answer => {
      this.loading = false;
      this.failed = !answer;
      this.users = asList(answer?.data);
      this.total = answer?.recordsTotal ?? 0;
    }));
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  rowLink = (user: any) => ['/pages/user-management/user', user.id];

  /** Nobody switches themselves off, and only a platform admin switches a platform admin. */
  canSwitch(user: any): boolean {
    return user.id !== Number(this.userService.getUserId())
      && (this.isSuperAdmin || !rolesOf(user).includes('SUPERADMIN'));
  }

  reload() {
    this.again.next();
  }

  /** Changes the address; the list follows it. A new search starts at page 1. */
  show(change: { q?: string; page?: number; store?: string }) {
    this.router.navigate([], {
      relativeTo: this.route,
      queryParamsHandling: 'merge',
      queryParams: Object.fromEntries(
        Object.entries({ page: null, ...change }).map(([key, value]) => [key, value || null])),
    });
  }

  /** Switching off ends the person's access, so it asks first. */
  setActive(user: any, active: boolean) {
    if (active) {
      this.saveActive(user, active);
      return;
    }
    this.confirm.ask({
      heading: 'USERS.SWITCH_OFF', text: 'USERS.SWITCH_OFF_TEXT', confirm: 'USERS.SWITCH_OFF_CONFIRM', danger: true,
      params: { name: `${user.firstName} ${user.lastName}` },
    }).subscribe(sure => {
      if (sure) {
        this.saveActive(user, active);
      }
    });
  }

  private saveActive(user: any, active: boolean) {
    this.saving.add(user.id);
    this.userService.updateUserEnabled({ ...user, active }).subscribe({
      next: () => {
        user.active = active;
        this.saving.delete(user.id);
        this.toastr.success(this.translate.instant('USER.AVAILABILITY'));
      },
      // the global error interceptor says why; the switch stays as it was
      error: () => this.saving.delete(user.id),
    });
  }

  private read(params: ParamMap) {
    const store = (this.isSuperAdmin && params.get('store')) || this.storage.getMerchant();
    this.search = params.get('q') || '';
    this.page = Math.max(1, Number(params.get('page')) || 1);
    this.loading = true;
    if (store !== this.store) {
      this.store = store;
      this.users = [];
    }
  }
}
