import { Location } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { forkJoin } from 'rxjs';
import { finalize } from 'rxjs/operators';

import { StorageService } from '../../../shared/services/storage.service';
import { asList } from '../../../shared/utils/as-list';
import { CategoryRow, categoryRows } from '../../../shared/utils/category-tree';
import { CategoryService } from '../../categories/services/category.service';
import { ProductService } from '../services/product.service';

/** The categories of a product. A tick is stored at once. */
@Component({
  selector: 'ngx-product-to-category',
  templateUrl: './product-to-category.component.html',
  styleUrls: ['./product-to-category.component.scss'],
  standalone: false,
})
export class ProductToCategoryComponent implements OnInit {
  categories: CategoryRow[] = [];
  chosen = new Set<number>();
  /** Categories whose change is being stored. */
  busy = new Set<number>();
  loading = false;
  failed = false;

  private id: string;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private location: Location,
    private categoryService: CategoryService,
    private productService: ProductService,
    private storageService: StorageService,
    private toastr: ToastrService,
    private translate: TranslateService,
  ) { }

  ngOnInit() {
    this.id = this.route.snapshot.paramMap.get('productId')
      || this.productService.getProductIdRoute(this.router, this.location);
    document.getElementById('tabs')?.scrollIntoView();
    this.load();
  }

  load() {
    this.loading = true;
    this.failed = false;
    forkJoin([
      this.categoryService.getCategoryByProductId(this.id),
      this.categoryService.getListOfCategories({ count: 1000, page: 0, lang: this.storageService.getLanguage() }),
    ]).pipe(finalize(() => this.loading = false)).subscribe({
      next: ([own, all]) => {
        const chosen = asList<any>(own?.categories);
        this.categories = categoryRows(all?.categories);
        // a category that is not in the list can still be taken off the product
        const missing = chosen.filter(c => !this.categories.some(row => row.id === c.id));
        this.categories.push(...categoryRows(missing.map(c => ({ ...c, children: [] }))));
        this.chosen = new Set(chosen.map(c => c.id));
      },
      error: () => this.failed = true,
    });
  }

  toggle(category: CategoryRow, box: HTMLInputElement) {
    const add = box.checked;
    this.busy.add(category.id);
    (add
      ? this.productService.addProductToCategory(this.id, category.id)
      : this.productService.removeProductFromCategory(this.id, category.id)
    ).pipe(finalize(() => this.busy.delete(category.id))).subscribe({
      next: () => {
        if (add) {
          this.chosen.add(category.id);
        } else {
          this.chosen.delete(category.id);
        }
      },
      error: () => {
        box.checked = !add;
        this.toastr.error(this.translate.instant('PRODUCT_FORM.CATEGORY_FAILED', { name: category.name }));
      },
    });
  }
}
