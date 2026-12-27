import { CdkDragDrop, moveItemInArray } from '@angular/cdk/drag-drop';
import { Component, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { combineLatest, concat, EMPTY, forkJoin, of, Subject, Subscription } from 'rxjs';
import { catchError, filter, finalize, map, startWith, switchMap, toArray } from 'rxjs/operators';

import { ChosenStoreService } from '../../../shared/services/chosen-store.service';
import { StorageService } from '../../../shared/services/storage.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog/confirm.service';
import { ProductService } from '../../products/services/product.service';
import { CategoryFormComponent } from '../category-form/category-form.component';
import { CategoryService } from '../services/category.service';
import { below, categoryNodes, CategoryNode } from './category-node';

/** The store's categories as a tree: show or hide, put in order, edit in a drawer, delete. */
@Component({
  selector: 'ngx-categories-list',
  templateUrl: './categories-list.component.html',
  styleUrls: ['./categories-list.component.scss'],
  standalone: false,
})
export class CategoriesListComponent implements OnInit, OnDestroy {
  /** The most the API gives at once. */
  readonly most = 200;
  readonly isSuperAdmin = !!this.storage.getUserRoles()?.isSuperadmin;

  store: string;
  nodes: CategoryNode[] = [];
  total = 0;
  loading = true;
  failed = false;
  /** An order is being stored. */
  ordering = false;
  /** Categories whose switch or deletion is being handled. */
  busy = new Set<number>();
  /** The drawer: open while set, with the category's id or null for a new one. */
  editing: { id: number | null } | null = null;

  @ViewChild(CategoryFormComponent) editor: CategoryFormComponent;

  private again = new Subject<void>();
  private subs = new Subscription();

  constructor(
    private categoryService: CategoryService,
    private productService: ProductService,
    private storage: StorageService,
    private route: ActivatedRoute,
    private router: Router,
    private chosenStore: ChosenStoreService,
    private confirm: ConfirmService,
    private translate: TranslateService,
    private toastr: ToastrService,
  ) { }

  /** Only when it is not the signed-in store (platform admin). */
  get storeParam(): string | undefined {
    return this.isSuperAdmin ? this.store : undefined;
  }

  ngOnInit() {
    // the addresses of the former edit and create pages open the drawer
    const id = this.route.snapshot.paramMap.get('id');
    if (id || this.route.snapshot.data.create) {
      this.editing = { id: id ? Number(id) : null };
    }
    this.subs.add(combineLatest([this.route.queryParamMap, this.again.pipe(startWith(null))]).pipe(
      switchMap(([params]) => {
        const store = this.chosenStore.of(params);
        if (store !== this.store) {
          this.store = store;
          this.nodes = [];
        }
        this.loading = true;
        return this.categoryService.getListOfCategories({
          store, lang: this.storage.getLanguage(), count: this.most, page: 0,
        }).pipe(catchError(() => of(null)));
      }),
    ).subscribe(answer => {
      this.loading = false;
      this.failed = !answer;
      this.nodes = categoryNodes(answer?.categories);
      this.total = answer?.recordsTotal || 0;
    }));
    this.subs.add(this.translate.onLangChange.subscribe(() => this.reload()));
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  reload() {
    this.again.next();
  }

  showStore(store: string) {
    this.router.navigate([], { relativeTo: this.route, queryParams: { store }, queryParamsHandling: 'merge' });
  }

  edit(node?: CategoryNode) {
    this.editing = { id: node?.id ?? null };
  }

  closeEditor() {
    const stored = this.editor?.stored;
    this.editing = null;
    if (this.route.snapshot.paramMap.get('id') || this.route.snapshot.data.create) {
      this.router.navigate(['/pages/catalogue/categories/categories-list'], { queryParamsHandling: 'preserve' });
    } else if (stored) {
      this.reload();
    }
  }

  setVisible(node: CategoryNode, visible: boolean) {
    this.busy.add(node.id);
    this.subs.add(this.categoryService.updateCategoryVisibility({ id: node.id, code: node.code, visible }, this.storeParam)
      .pipe(finalize(() => this.busy.delete(node.id)))
      .subscribe({
        next: () => {
          node.visible = visible;
          this.toastr.success(this.translate.instant(visible ? 'CATEGORIES.NOW_SHOWN' : 'CATEGORIES.NOW_HIDDEN', node));
        },
        error: () => { },
      }));
  }

  drop(event: CdkDragDrop<CategoryNode[]>) {
    this.place(event.container.data, event.previousIndex, event.currentIndex);
  }

  /** Moves a category among its siblings and stores the new positions, one by one. */
  place(siblings: CategoryNode[], from: number, to: number) {
    if (this.ordering || from === to || to < 0 || to >= siblings.length) {
      return;
    }
    const name = siblings[from].name;
    moveItemInArray(siblings, from, to);
    const changed = siblings.map((node, index) => ({ node, sortOrder: index + 1 }))
      .filter(({ node, sortOrder }) => node.sortOrder !== sortOrder);
    this.ordering = true;
    // not among the subscriptions that end with the screen: half an order would be left
    concat(...changed.map(({ node, sortOrder }) =>
      this.categoryService.changeCategory(node.id, { sortOrder }, this.storeParam).pipe(
        map(() => node.sortOrder = sortOrder)),
    )).pipe(toArray(), finalize(() => this.ordering = false)).subscribe({
      next: () => this.toastr.success(this.translate.instant('CATEGORIES.ORDER_SAVED', { name })),
      // some positions may be stored: show what the store has now
      error: () => {
        this.toastr.error(this.translate.instant('CATEGORIES.ORDER_FAILED'));
        this.reload();
      },
    });
  }

  /**
   * The API deletes the products of a deleted category, also those that are in other categories. So a
   * category is only deleted while it and its subcategories are empty.
   */
  remove(node: CategoryNode) {
    const all = [node, ...below(node)];
    const count = (id: number) => this.productService.getListOfProducts({
      store: this.store, lang: this.storage.getLanguage(), origin: 'admin', sort: 'NEWEST', count: 1, page: 0, categoryIds: id,
    }).pipe(map(answer => ({ id, products: answer.recordsTotal as number })));
    this.busy.add(node.id);
    this.subs.add(forkJoin(all.map(({ id }) => count(id))).pipe(
      finalize(() => this.busy.delete(node.id)),
      switchMap(counts => {
        const full = counts.find(c => !(c.products === 0));
        return full ? this.refuse(node, full) : this.askToDelete(node, all.length - 1);
      }),
    ).subscribe({
      next: () => {
        this.toastr.success(this.translate.instant('CATEGORIES.DELETED', node));
        this.reload();
      },
      error: () => this.toastr.error(this.translate.instant('CATEGORIES.DELETE_FAILED', node)),
    }));
  }

  private refuse(node: CategoryNode, full: { id: number; products: number }) {
    return this.confirm.ask({
      heading: 'CATEGORIES.NOT_EMPTY', text: 'CATEGORIES.NOT_EMPTY_TEXT', confirm: 'CATEGORIES.SHOW_PRODUCTS',
      params: { name: node.name },
    }).pipe(switchMap(show => {
      if (show) {
        this.router.navigate(['/pages/catalogue/products/products-list'],
          { queryParams: { category: full.id, store: this.storeParam } });
      }
      return EMPTY;
    }));
  }

  private askToDelete(node: CategoryNode, subcategories: number) {
    return this.confirm.ask({
      heading: 'CATEGORIES.DELETE', text: subcategories ? 'CATEGORIES.DELETE_WITH_SUBS' : 'CATEGORIES.DELETE_TEXT',
      confirm: 'COMMON.DELETE', danger: true, params: { name: node.name, count: subcategories },
    }).pipe(
      filter(yes => yes),
      switchMap(() => this.categoryService.deleteCategory(node.id, this.storeParam)),
    );
  }
}
