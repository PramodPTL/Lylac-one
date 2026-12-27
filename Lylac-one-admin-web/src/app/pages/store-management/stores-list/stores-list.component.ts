import { Component, OnDestroy, OnInit } from '@angular/core';
import { ActivatedRoute, ParamMap, Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { combineLatest, of, Subject, Subscription } from 'rxjs';
import { catchError, startWith, switchMap, tap } from 'rxjs/operators';

import { ChosenStoreService } from '../../shared/services/chosen-store.service';
import { CurrentStoreService } from '../../shared/services/current-store.service';
import { SecurityService } from '../../shared/services/security.service';
import { StorageService } from '../../shared/services/storage.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { DataColumn, RowAction } from '../../shared/ui/data-table/data-table.component';
import { asList } from '../../shared/utils/as-list';
import { storeStatus } from '../../shared/utils/store-status';
import { StoreService } from '../services/store.service';

/** All stores for the platform admin, a retailer's own group for others. Search and page are in the address. */
@Component({
  selector: 'ngx-stores-list',
  templateUrl: './stores-list.component.html',
  styleUrls: ['./stores-list.component.scss'],
  standalone: false,
})
export class StoresListComponent implements OnInit, OnDestroy {
  readonly perPage = 20;
  readonly isSuperAdmin = !!this.securityService.isSuperAdmin();
  readonly status = storeStatus;
  readonly columns: DataColumn[] = [
    { key: 'name', title: 'COMMON.STORE_NAME' },
    { key: 'code', title: 'COMMON.CODE' },
    { key: 'address.city', title: 'STORE_FORM.CITY' },
    { key: 'email', title: 'COMMON.EMAIL_ADDRESS' },
    { key: 'status', title: 'COMMON.STATUS' },
    { key: 'live', title: 'NAV.STOREFRONT' },
  ];
  /** Only the platform admin deletes stores; the default store and one's own cannot be deleted. */
  readonly actions: RowAction[] = this.isSuperAdmin ? [{
    id: 'delete', label: 'COMMON.DELETE',
    when: store => store.code !== 'DEFAULT' && store.code !== this.storage.getMerchant(),
  }] : [];

  search = '';
  page = 1;
  stores: any[] = [];
  total = 0;
  loading = true;
  failed = false;

  private again = new Subject<void>();
  private subs = new Subscription();

  constructor(
    private storeService: StoreService,
    private currentStore: CurrentStoreService,
    private chosenStore: ChosenStoreService,
    private securityService: SecurityService,
    private storage: StorageService,
    private route: ActivatedRoute,
    private router: Router,
    private confirm: ConfirmService,
    private toastr: ToastrService,
    private translate: TranslateService,
  ) { }

  ngOnInit() {
    this.subs.add(combineLatest([this.route.queryParamMap, this.again.pipe(startWith(null))]).pipe(
      tap(([params]) => this.read(params)),
      // a slow answer for the last search must not land in this one
      switchMap(() => this.storeService.getListOfStores({
        store: this.storage.getMerchant(),
        count: this.perPage,
        page: this.page - 1,
        ...(this.search ? { name: this.search } : {}),
      }).pipe(catchError(() => of(null)))),
    ).subscribe(answer => {
      this.loading = false;
      this.failed = !answer;
      this.stores = asList(answer?.data);
      this.total = answer?.recordsTotal ?? 0;
    }));
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  rowLink = (store: any) => ['/pages/store-management/store', store.code];

  liveUrl(store: any): string {
    return this.currentStore.liveUrl(store);
  }

  reload() {
    this.again.next();
  }

  /** Changes the address; the list follows it. A new search starts at page 1. */
  show(change: { q?: string; page?: number }) {
    this.router.navigate([], {
      relativeTo: this.route,
      queryParamsHandling: 'merge',
      queryParams: Object.fromEntries(
        Object.entries({ page: null, ...change }).map(([key, value]) => [key, value || null])),
    });
  }

  remove(store: any) {
    this.confirm.ask({
      heading: 'STORES.DELETE', text: 'STORES.DELETE_TEXT', confirm: 'STORES.DELETE_CONFIRM', danger: true,
      params: { name: store.name },
    }).subscribe(sure => {
      if (sure) {
        this.storeService.deleteStore(store.code).subscribe({
          next: () => {
            this.chosenStore.forget(store.code);
            this.toastr.success(this.translate.instant('STORE_FORM.STORE_REMOVED'));
            if (this.stores.length === 1 && this.page > 1) {
              this.show({ page: this.page - 1 });
            } else {
              this.reload();
            }
          },
          // the global error interceptor says why
          error: () => { },
        });
      }
    });
  }

  private read(params: ParamMap) {
    this.search = params.get('q') || '';
    this.page = Math.max(1, Number(params.get('page')) || 1);
    this.loading = true;
  }
}
