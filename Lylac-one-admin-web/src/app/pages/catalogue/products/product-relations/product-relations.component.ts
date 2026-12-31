import { Component, Input, OnDestroy, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { Subject, Subscription, of } from 'rxjs';
import { catchError, debounceTime, distinctUntilChanged, switchMap } from 'rxjs/operators';
import { ProductService } from '../services/product.service';
import {
  addable, asLinkedProduct, LinkedProduct, productRows, RELATIONS_MAX, RELATION_TYPES, RelationType,
} from './product-relations';

interface RelationList {
  type: RelationType;
  items: LinkedProduct[];
  loading: boolean;
  failed: boolean;
  query: string;
  results: LinkedProduct[];
  searching: boolean;
}

/**
 * Related products and "Bought together" on the product form (storefront plan §8.8). Each list
 * is saved as it changes through /api/v1/private/product/{id}/related, so it cannot fail the
 * product save. Only the store's own products can be linked, at most 10 of each kind.
 */
@Component({
  selector: 'ngx-product-relations',
  templateUrl: './product-relations.component.html',
  styleUrls: ['./product-relations.component.scss'],
  standalone: false,
})
export class ProductRelationsComponent implements OnInit, OnDestroy {
  @Input() productId: number;
  /** The product's store, when it may not be the signed-in one. */
  @Input() store: string;

  readonly max = RELATIONS_MAX;
  lists: RelationList[] = RELATION_TYPES.map(type => ({
    type, items: [], loading: false, failed: false, query: '', results: [], searching: false,
  }));

  private searches = new Map<RelationType, Subject<string>>();
  /** Reads only: an addition or removal that was sent is left to finish. */
  private subscriptions = new Subscription();

  constructor(
    private productService: ProductService,
    private toastr: ToastrService,
    private translate: TranslateService,
  ) {}

  ngOnInit() {
    this.lists.forEach(list => {
      const terms = new Subject<string>();
      this.searches.set(list.type, terms);
      this.subscriptions.add(terms.pipe(
        debounceTime(300),
        distinctUntilChanged(),
        switchMap(term => {
          if (term.trim().length < 2) {
            return of([]);
          }
          list.searching = true;
          return this.productService.searchProducts(term.trim(), this.store).pipe(catchError(() => of([])));
        }),
      ).subscribe(answer => {
        list.searching = false;
        list.results = addable(productRows(answer), this.productId, list.items);
      }));
      this.load(list);
    });
  }

  ngOnDestroy() {
    this.subscriptions.unsubscribe();
  }

  load(list: RelationList) {
    if (!this.productId) {
      return;
    }
    list.loading = true;
    list.failed = false;
    this.subscriptions.add(this.productService.getRelations(this.productId, list.type, this.store).subscribe(rows => {
      list.items = productRows(rows).map(asLinkedProduct).filter((row): row is LinkedProduct => !!row);
      list.loading = false;
    }, () => {
      list.failed = true;
      list.loading = false;
    }));
  }

  search(list: RelationList, term: string) {
    list.query = term;
    this.searches.get(list.type)?.next(term);
  }

  add(list: RelationList, product: LinkedProduct) {
    if (list.items.length >= this.max) {
      return;
    }
    this.productService.addRelation(this.productId, product.id, list.type, this.store).subscribe(() => {
      list.items = [...list.items, product];
      list.results = list.results.filter(row => row.id !== product.id);
      this.toastr.success(this.translate.instant('PRODUCT_RELATED.ADDED', { name: product.name }));
    }, error => this.toastr.error(error?.error?.message || this.translate.instant('PRODUCT_RELATED.SAVE_FAILED')));
  }

  remove(list: RelationList, product: LinkedProduct) {
    this.productService.removeRelation(this.productId, product.id, list.type, this.store).subscribe(() => {
      list.items = list.items.filter(row => row.id !== product.id);
      this.toastr.success(this.translate.instant('PRODUCT_RELATED.REMOVED', { name: product.name }));
    }, error => this.toastr.error(error?.error?.message || this.translate.instant('PRODUCT_RELATED.SAVE_FAILED')));
  }
}
