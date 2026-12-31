import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { forkJoin } from 'rxjs';
import { finalize } from 'rxjs/operators';

import { ChosenStoreService } from '../../../shared/services/chosen-store.service';
import { ProductService } from '../services/product.service';

@Component({
  selector: 'ngx-product-details',
  templateUrl: './product-details.component.html',
  styleUrls: ['./product-details.component.scss'],
  standalone: false,
})
export class ProductDetailsComponent implements OnInit {
  product: any;
  loading = false;
  failed = false;

  constructor(
    private activatedRoute: ActivatedRoute,
    private productService: ProductService,
    private chosenStore: ChosenStoreService,
  ) { }

  ngOnInit() {
    this.load();
  }

  load() {
    this.loading = true;
    this.failed = false;
    const id = this.activatedRoute.snapshot.paramMap.get('id');
    const store = this.chosenStore.of(this.activatedRoute.snapshot.queryParamMap);
    forkJoin([this.productService.getProductById(id, store), this.productService.getProductDefinitionById(id, store)])
      .pipe(finalize(() => this.loading = false))
      .subscribe({
        // the product's own flag follows its stock; saving that one would overwrite the stored switch
        next: ([product, { canBePurchased }]) => this.product = { ...product, canBePurchased },
        error: () => this.failed = true,
      });
  }
}
