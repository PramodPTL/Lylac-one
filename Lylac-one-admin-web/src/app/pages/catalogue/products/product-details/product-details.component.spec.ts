import { NO_ERRORS_SCHEMA } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute } from '@angular/router';
import { of, throwError } from 'rxjs';

import { AdminTestingModule } from '../../../../testing/admin-testing.module';
import { ProductService } from '../services/product.service';
import { ProductDetailsComponent } from './product-details.component';

describe('ProductDetailsComponent', () => {
  it('offers to try again, and takes "can be bought" from the definition', () => {
    const getProductById = jasmine.createSpy().and
      .returnValues(throwError(() => new Error()), of({ id: 5, canBePurchased: false }));
    const getProductDefinitionById = () => of({ canBePurchased: true });
    TestBed.configureTestingModule({
      imports: [AdminTestingModule],
      declarations: [ProductDetailsComponent],
      providers: [
        { provide: ProductService, useValue: { getProductById, getProductDefinitionById } },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: { get: () => '5' } } } },
      ],
      schemas: [NO_ERRORS_SCHEMA],
    });
    const fixture = TestBed.createComponent(ProductDetailsComponent);
    fixture.detectChanges();
    const page: HTMLElement = fixture.nativeElement;
    expect(page.querySelector('ngx-product-form')).toBeNull();
    page.querySelector('ngx-error-state').dispatchEvent(new Event('retry'));
    fixture.detectChanges();
    expect(getProductById).toHaveBeenCalledWith('5');
    expect(page.querySelector('ngx-product-form')).not.toBeNull();
    expect(page.querySelector('ngx-error-state')).toBeNull();
    // the stored switch, not the one that follows the stock
    expect(fixture.componentInstance.product).toEqual({ id: 5, canBePurchased: true });
  });
});
