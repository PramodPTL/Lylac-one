import { Component, Input, OnChanges, OnDestroy, OnInit } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { Observable, Subscription } from 'rxjs';

import { environment } from '../../../../environments/environment';
import { CategoryService } from '../../catalogue/categories/services/category.service';
import { CurrentStoreService } from '../../shared/services/current-store.service';
import { StoreService } from '../../store-management/services/store.service';

const ENOUGH_PRODUCTS = 5;

interface Step {
  id: 'logo' | 'theme' | 'categories' | 'products' | 'share';
  link?: string;
  /** Null while it is not known, also when the check failed. */
  done: boolean | null;
}

/** What a new store still needs before customers can use it. It goes away when all is done. */
@Component({
  selector: 'ngx-setup-checklist',
  templateUrl: './setup-checklist.component.html',
  styleUrls: ['./setup-checklist.component.scss'],
  standalone: false,
})
export class SetupChecklistComponent implements OnInit, OnChanges, OnDestroy {
  @Input() store: any;
  /** Number of products in the store, from the dashboard's statistics. */
  @Input() products: number;

  steps: Step[] = [];
  url: string;

  private subs = new Subscription();

  constructor(
    private currentStore: CurrentStoreService,
    private stores: StoreService,
    private categories: CategoryService,
    private translate: TranslateService,
    private toastr: ToastrService,
  ) { }

  get doneCount(): number {
    return this.steps.filter(step => step.done).length;
  }

  /** Not before every answer is in, so a finished store never sees the list flash by. */
  get shown(): boolean {
    return this.steps.length > 0 && this.steps.some(step => step.done === false);
  }

  private get sharedKey(): string {
    return `ly.link-copied.${this.store.code}`;
  }

  ngOnInit() {
    const code = this.store.code;
    const ownCategories = environment.mode !== 'MARKETPLACE';
    this.url = this.currentStore.liveUrl(this.store);
    this.steps = [
      { id: 'logo', link: `/pages/store-management/store-branding/${code}`, done: !!this.store.logo },
      { id: 'theme', link: `/pages/store-management/store-landing/${code}`, done: null },
      ...(ownCategories ? [{ id: 'categories', link: '/pages/catalogue/categories', done: null } as Step] : []),
      { id: 'products', link: '/pages/catalogue/products', done: null },
      // only this browser knows that the link was copied
      ...(this.url ? [{ id: 'share', done: localStorage.getItem(this.sharedKey) === 'true' } as Step] : []),
    ];
    this.check('theme', this.stores.getStorefrontSettings(code), answer => !!answer?.themeConfig);
    if (ownCategories) {
      this.check('categories', this.categories.getListOfCategories({ lang: null, store: code, count: 1, page: 0 }),
        answer => answer?.recordsTotal > 0);
    }
    this.ngOnChanges();
  }

  ngOnChanges() {
    const step = this.steps.find(one => one.id === 'products');
    if (step) {
      step.done = this.products == null ? null : this.products >= ENOUGH_PRODUCTS;
    }
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  async share() {
    try {
      await navigator.clipboard.writeText(this.url);
    } catch {
      this.toastr.error(this.translate.instant('SETUP.COPY_FAILED'));
      return;
    }
    localStorage.setItem(this.sharedKey, 'true');
    this.steps.find(step => step.id === 'share').done = true;
    this.toastr.success(this.translate.instant('SETUP.COPIED'));
  }

  private check(id: Step['id'], call: Observable<any>, isDone: (answer: any) => boolean) {
    this.subs.add(call.subscribe({
      next: answer => this.steps.find(step => step.id === id).done = isDone(answer),
      error: () => { },
    }));
  }
}
