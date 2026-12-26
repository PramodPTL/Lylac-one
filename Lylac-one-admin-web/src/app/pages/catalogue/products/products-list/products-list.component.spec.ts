import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';
import { ProductService } from '../services/product.service';
import { ProductsListComponent } from './products-list.component';

describe('ProductsListComponent', () => {
  let products: jasmine.SpyObj<ProductService>;

  beforeEach(() => {
    signInTestAdmin();
    products = jasmine.createSpyObj('ProductService', {
      getListOfProducts: of({
        recordsTotal: 1,
        products: [{ id: 5, sku: 'DOLO', quantity: 3, available: true, description: { name: 'Dolo 650' }, price: 30 }],
      }),
    });
    TestBed.configureTestingModule(adminTestingModule(ProductsListComponent, {
      providers: [{ provide: ProductService, useValue: products }],
    }));
  });

  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('lists the products of the signed-in store', () => {
    const component = TestBed.createComponent(ProductsListComponent).componentInstance;
    component.getList();

    const params = products.getListOfProducts.calls.mostRecent().args[0] as any;
    expect(params.store).toBe('TEST_STORE');
    expect(params.page).toBe(0);
    expect(component.totalCount).toBe(1);
    expect(component.products[0].name).toBe('Dolo 650');
    expect(component.loadingList).toBeFalse();
  });
});
