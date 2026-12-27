import { Component, HostListener, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { Observable, of, Subscription } from 'rxjs';

import { ChosenStoreService } from '../../shared/services/chosen-store.service';
import { CurrentStoreService } from '../../shared/services/current-store.service';
import { SecurityService } from '../../shared/services/security.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { storeStatus } from '../../shared/utils/store-status';
import { StoreService } from '../services/store.service';
import { StoreFormComponent } from '../store-form/store-form.component';

/** One store: its state, the ways into its other screens, and its data. Without a code in the address: your own. */
@Component({
  selector: 'ngx-store-detail-info',
  templateUrl: './store-detail-info.component.html',
  styleUrls: ['./store-detail-info.component.scss'],
  standalone: false,
})
export class StoreDetailInfoComponent implements OnInit, OnDestroy {
  @ViewChild(StoreFormComponent) form: StoreFormComponent;

  readonly status = storeStatus;
  readonly isSuperAdmin = !!this.securityService.isSuperAdmin();
  readonly isAnAdmin = !!this.securityService.isAnAdmin();

  /** The code in the address; empty on the page of your own store. */
  opened: string;
  store: any;
  loading = true;
  failed = false;

  private subs = new Subscription();

  constructor(
    private storeService: StoreService,
    private currentStore: CurrentStoreService,
    private chosenStore: ChosenStoreService,
    private securityService: SecurityService,
    private confirm: ConfirmService,
    private toastr: ToastrService,
    private translate: TranslateService,
    private route: ActivatedRoute,
    private router: Router,
  ) { }

  get own(): string {
    return localStorage.getItem('merchant');
  }

  get code(): string {
    return this.opened || this.own;
  }

  get liveUrl(): string {
    return this.currentStore.liveUrl(this.store);
  }

  /** The platform admin may delete any store but the default one and the one they are signed in to. */
  get canDelete(): boolean {
    return this.isSuperAdmin && !!this.opened && this.code !== 'DEFAULT' && this.code !== this.own;
  }

  /** The browser's own question before a reload or a closed tab. */
  @HostListener('window:beforeunload', ['$event'])
  beforeUnload(event: Event) {
    if (this.form?.dirty) {
      event.preventDefault();
    }
  }

  ngOnInit() {
    this.subs.add(this.route.paramMap.subscribe(params => {
      this.opened = params.get('code') || '';
      this.store = null;
      this.load();
    }));
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  load() {
    this.loading = true;
    this.failed = false;
    this.subs.add(this.storeService.getStore(this.code).subscribe({
      next: store => {
        this.store = store;
        this.loading = false;
      },
      error: () => {
        this.failed = true;
        this.loading = false;
      },
    }));
  }

  /** Asked by the router before it leaves this page. */
  canDeactivate(): Observable<boolean> {
    return this.form ? this.form.canLeave() : of(true);
  }

  saved() {
    this.load();
    // the header shows the signed-in user's own store
    if (this.code === this.own) {
      this.currentStore.refresh().subscribe({ error: () => { } });
    }
  }

  remove() {
    this.confirm.ask({
      heading: 'STORES.DELETE', text: 'STORES.DELETE_TEXT', confirm: 'STORES.DELETE_CONFIRM', danger: true,
      params: { name: this.store.name },
    }).subscribe(sure => {
      if (sure) {
        this.storeService.deleteStore(this.code).subscribe({
          next: () => {
            this.form?.form.markAsPristine();
            this.chosenStore.forget(this.code);
            this.toastr.success(this.translate.instant('STORE_FORM.STORE_REMOVED'));
            this.router.navigate(['/pages/store-management/stores-list']);
          },
          // the global error interceptor says why
          error: () => { },
        });
      }
    });
  }
}
