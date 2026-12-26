import { NO_ERRORS_SCHEMA } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute } from '@angular/router';
import { of, throwError } from 'rxjs';

import { AdminTestingModule } from '../../../../testing/admin-testing.module';
import { CategoryService } from '../../categories/services/category.service';
import { ProductService } from '../services/product.service';
import { ProductToCategoryComponent } from './product-to-category.component';

describe('ProductToCategoryComponent', () => {
  let fixture: ComponentFixture<ProductToCategoryComponent>;
  let products: jasmine.SpyObj<ProductService>;
  const boxes = (): HTMLInputElement[] => Array.from(fixture.nativeElement.querySelectorAll('input'));

  beforeEach(() => {
    products = jasmine.createSpyObj('ProductService',
      ['getProductIdRoute', 'addProductToCategory', 'removeProductFromCategory']);
    products.getProductIdRoute.and.returnValue('3');
    products.addProductToCategory.and.returnValue(of({}));
    products.removeProductFromCategory.and.returnValue(of({}));
    TestBed.configureTestingModule({
      imports: [AdminTestingModule],
      declarations: [ProductToCategoryComponent],
      providers: [
        { provide: ProductService, useValue: products },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: { get: () => null } } } },
        {
          provide: CategoryService, useValue: {
            getCategoryByProductId: () => of({ categories: [{ id: 2, code: 'syrup' }] }),
            getListOfCategories: () =>
              of({ categories: [{ id: 1, code: 'fever', children: [{ id: 2, code: 'syrup' }] }] }),
          },
        },
      ],
      schemas: [NO_ERRORS_SCHEMA],
    });
    fixture = TestBed.createComponent(ProductToCategoryComponent);
    fixture.detectChanges();
  });

  it('ticks the categories of the product and stores each change', () => {
    expect(boxes().map(b => b.checked)).toEqual([false, true]);
    boxes()[0].click();
    expect(products.addProductToCategory).toHaveBeenCalledWith('3', 1);
    boxes()[1].click();
    expect(products.removeProductFromCategory).toHaveBeenCalledWith('3', 2);
    expect([...fixture.componentInstance.chosen]).toEqual([1]);
  });

  it('puts the tick back when the change is not stored', () => {
    products.addProductToCategory.and.returnValue(throwError(() => new Error()));
    boxes()[0].click();
    fixture.detectChanges();
    expect(boxes()[0].checked).toBeFalse();
    expect(fixture.componentInstance.chosen.has(1)).toBeFalse();
  });
});
