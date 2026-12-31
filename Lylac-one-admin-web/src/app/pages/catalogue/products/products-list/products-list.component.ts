import { Component, OnDestroy, OnInit, ViewChild } from '@angular/core';
import { ActivatedRoute, ParamMap, Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { combineLatest, Observable, of, Subject, Subscription } from 'rxjs';
import { catchError, filter, startWith, switchMap, tap } from 'rxjs/operators';

import { ChosenStoreService } from '../../../shared/services/chosen-store.service';
import { ManufactureService } from '../../../shared/services/manufacture.service';
import { StorageService } from '../../../shared/services/storage.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog/confirm.service';
import { DataColumn, RowAction } from '../../../shared/ui/data-table/data-table.component';
import { FilterSelect } from '../../../shared/ui/filter-bar/filter-bar.component';
import { asList } from '../../../shared/utils/as-list';
import { listChange, ListQuery, PAGE_SIZES, readListQuery, SortDirection } from '../../../shared/utils/list-query';
import { categoryOptions } from '../../../shared/utils/category-tree';
import { CategoryService } from '../../categories/services/category.service';
import { amountOf, regularPrice } from '../price/amount';
import { ProductEditorComponent } from '../product-editor/product-editor.component';
import { ProductService } from '../services/product.service';

/** The store's products. Search, filters, page and (platform admin) store are in the address. */
@Component({
  selector: 'ngx-products-list',
  templateUrl: './products-list.component.html',
  styleUrls: ['./products-list.component.scss'],
  standalone: false,
})
export class ProductsListComponent implements OnInit, OnDestroy {
  readonly pageSizes = PAGE_SIZES;
  readonly sorts = ['name', 'price', 'date'];
  readonly isSuperAdmin = !!this.storage.getUserRoles()?.isSuperadmin;
  readonly columns: DataColumn[] = [
    { key: 'name', title: 'PRODUCTS.PRODUCT', sort: 'name' },
    { key: 'manufacturer.description.name', title: 'PRODUCTS.BRAND' },
    { key: 'price', title: 'PRODUCTS.PRICE', type: 'money', sort: 'price' },
    { key: 'quantity', title: 'PRODUCTS.STOCK', type: 'number' },
    { key: 'available', title: 'PRODUCTS.SHOWN' },
  ];
  readonly actions: RowAction[] = [{ id: 'delete', label: 'COMMON.DELETE' }];

  readonly regularPrice = regularPrice;

  store: string;
  search = '';
  /** Chosen values of the selects: category, brand, shown. */
  chosen: Record<string, string> = {};
  selects: FilterSelect[] = [];
  /** Search and selects together, to save them under a name. */
  filters: Record<string, string> = {};
  /** Categories and brands belong to a store, so saved filters do too. */
  filterKey = '';
  list: ListQuery = { page: 1, size: 20, sort: null, direction: null };

  products: any[] = [];
  total = 0;
  loading = true;
  failed = false;
  /** Products whose switch is being saved. */
  saving = new Set<number>();
  /** The drawer: open while set, with the product's id or null for a new one. */
  editing: { id: number | null } | null = null;

  @ViewChild(ProductEditorComponent) editor: ProductEditorComponent;

  private categories: { value: string; label: string }[] = [];
  private brands: { value: string; label: string }[] = [];
  private again = new Subject<void>();
  private subs = new Subscription();

  constructor(
    private productService: ProductService,
    private categoryService: CategoryService,
    private manufacturers: ManufactureService,
    private storage: StorageService,
    private route: ActivatedRoute,
    private router: Router,
    private chosenStore: ChosenStoreService,
    private confirm: ConfirmService,
    private translate: TranslateService,
    private toastr: ToastrService,
  ) { }

  get filtered(): boolean {
    return !!this.search || Object.values(this.chosen).some(value => !!value);
  }

  /** Only when it is not the signed-in store (platform admin). */
  get storeParam(): string | undefined {
    return this.isSuperAdmin ? this.store : undefined;
  }

  ngOnInit() {
    this.subs.add(combineLatest([this.route.queryParamMap, this.again.pipe(startWith(null))]).pipe(
      tap(([params]) => this.read(params)),
      switchMap(() => this.find()),
    ).subscribe(answer => {
      this.loading = false;
      this.failed = !answer;
      this.products = asList(answer?.products);
      this.total = answer?.recordsTotal ?? 0;
    }));
    this.subs.add(this.translate.onLangChange.subscribe(() => {
      this.loadChoices();
      this.reload();
    }));
  }

  ngOnDestroy() {
    this.subs.unsubscribe();
  }

  reload() {
    this.again.next();
  }

  /** Changes the address; the list follows it. A new filter starts at page 1. */
  show(change: Record<string, any>) {
    this.router.navigate([], { relativeTo: this.route, queryParamsHandling: 'merge', queryParams: listChange(change) });
  }

  clear() {
    this.apply({});
  }

  apply(filters: Record<string, string>) {
    this.show({ q: null, category: null, brand: null, shown: null, ...filters });
  }

  /** Opens the drawer: a product of the list, or a new one. */
  edit(product?: any) {
    this.editing = { id: product?.id ?? null };
  }

  closeEditor() {
    // a part may have been saved before the rest failed
    const stored = this.editor?.stored;
    this.editing = null;
    if (stored) {
      this.reload();
    }
  }

  /** The switch moves only when the API has saved it. */
  setShown(product: any, available: boolean) {
    this.change(product, { available }, available ? 'PRODUCTS.NOW_SHOWN' : 'PRODUCTS.NOW_HIDDEN');
  }

  setQuantity(product: any, quantity: number) {
    this.change(product, { quantity }, 'PRODUCTS.STOCK_SAVED');
  }

  /** During a sale this is still the regular price; the discount is changed in the drawer. */
  setPrice(product: any, price: number) {
    if (product.discounted && price <= Number(amountOf(product.finalPrice))) {
      this.toastr.warning(this.translate.instant('PRODUCTS.BELOW_DISCOUNT', { price: product.finalPrice }));
      return;
    }
    this.change(product, { price }, 'PRODUCTS.PRICE_SAVED');
  }

  remove(product: any) {
    this.subs.add(this.confirm.ask({
      heading: 'PRODUCTS.DELETE', text: 'PRODUCTS.DELETE_TEXT', confirm: 'COMMON.DELETE', danger: true,
      params: { name: product.description?.name },
    }).pipe(
      filter(yes => yes),
      switchMap(() => this.productService.deleteProduct(product.id, this.storeParam)),
    ).subscribe({
      next: () => {
        this.toastr.success(this.translate.instant('PRODUCT.PRODUCT_REMOVED'));
        // the last one of a page takes the page with it
        if (this.products.length === 1 && this.list.page > 1) {
          this.show({ page: this.list.page - 1 });
        } else {
          this.reload();
        }
      },
      error: () => { },
    }));
  }

  sortBy(state: { sort: string | null; direction: SortDirection | null }) {
    this.show({ sort: state.sort, dir: state.direction });
  }

  private change(product: any, change: { available?: boolean; quantity?: number; price?: number }, done: string) {
    this.saving.add(product.id);
    this.subs.add(this.productService.changeInList(product.id, change, this.storeParam).subscribe({
      next: now => {
        this.saving.delete(product.id);
        Object.assign(product, now);
        this.toastr.success(this.translate.instant(done, { name: product.description?.name }));
        if (change.price !== undefined) {
          // the API writes the price with its currency
          this.reload();
        }
      },
      error: () => this.saving.delete(product.id),
    }));
  }

  private read(params: ParamMap) {
    const store = this.chosenStore.of(params);
    this.search = params.get('q') || '';
    this.chosen = Object.fromEntries(['category', 'brand', 'shown'].map(key => [key, params.get(key) || '']));
    this.filters = { q: this.search, ...this.chosen };
    this.filterKey = `ly-filters:products:${this.storage.getUserId()}:${store}`;
    this.list = readListQuery(params, { sorts: this.sorts });
    this.loading = true;
    if (store !== this.store) {
      this.store = store;
      this.products = [];
      this.loadChoices();
    }
  }

  /** The API's product orders (ADR 0050): name, price or date, in either direction; newest first by default. */
  private apiSort(): string {
    const down = this.list.direction === 'desc';
    switch (this.list.sort) {
      case 'name': return down ? 'NAME_DESC' : 'NAME_ASC';
      case 'price': return down ? 'PRICE_DESC' : 'PRICE_ASC';
      case 'date': return down ? 'NEWEST' : 'OLDEST';
      default: return 'NEWEST';
    }
  }

  /** The API joins name and SKU with "and", so the SKU is tried when no name matches. */
  private find(): Observable<any> {
    const query = {
      store: this.store,
      lang: this.storage.getLanguage(),
      count: this.list.size,
      page: this.list.page - 1,
      origin: 'admin',
      // newest first unless a column is sorted; the API answers 500 to a category filter without a sort for this origin
      sort: this.apiSort(),
      ...(this.chosen.category ? { categoryIds: this.chosen.category } : {}),
      ...(this.chosen.brand ? { manufacturerId: this.chosen.brand } : {}),
      ...(this.chosen.shown ? { available: this.chosen.shown } : {}),
    };
    const list = (more: Record<string, string>) => this.productService.getListOfProducts({ ...query, ...more });
    return (this.search
      ? list({ name: this.search }).pipe(
        switchMap(answer => answer?.recordsTotal ? of(answer) : list({ sku: this.search })))
      : list({})
    ).pipe(catchError(() => of(null)));
  }

  private loadChoices() {
    const query = { lang: this.storage.getLanguage(), store: this.store, count: 200, page: 0 };
    this.categories = this.brands = [];
    this.buildSelects();
    // a filter whose choices cannot be read is left out; the list still works
    this.subs.add(this.categoryService.getListOfCategories(query).subscribe({
      next: answer => {
        this.categories = categoryOptions(answer?.categories);
        this.buildSelects();
      },
      error: () => { },
    }));
    this.subs.add(this.manufacturers.getManufacturers(this.store).subscribe({
      next: list => {
        this.brands = asList<any>(list)
          .map(brand => ({ value: `${brand.id}`, label: brand.description?.name || brand.code }))
          .sort((a, b) => a.label.localeCompare(b.label));
        this.buildSelects();
      },
      error: () => { },
    }));
  }

  private buildSelects() {
    const say = (key: string) => this.translate.instant(`PRODUCTS.${key}`);
    this.selects = [
      { key: 'category', label: say('CATEGORY'), all: say('ALL_CATEGORIES'), options: this.categories },
      { key: 'brand', label: say('BRAND'), all: say('ALL_BRANDS'), options: this.brands },
      {
        key: 'shown', label: say('SHOWN'), all: say('SHOWN_AND_HIDDEN'),
        options: [{ value: 'true', label: say('SHOWN') }, { value: 'false', label: say('HIDDEN') }],
      },
    ].filter(select => select.options.length);
  }
}
