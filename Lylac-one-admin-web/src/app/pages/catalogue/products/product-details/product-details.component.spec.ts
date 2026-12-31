import { NO_ERRORS_SCHEMA } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { of, throwError } from 'rxjs';

import { signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';
import { AdminTestingModule } from '../../../../testing/admin-testing.module';
import { ProductService } from '../services/product.service';
import { ProductDetailsComponent } from './product-details.component';

describe('ProductDetailsComponent', () => {
  afterEach(() => signOutTestAdmin());

  it('offers to try again, and takes "can be bought" from the definition', () => {
    signInTestAdmin();
    const getProductById = jasmine.createSpy().and
      .returnValues(throwError(() => new Error()), of({ id: 5, canBePurchased: false }));
    const getProductDefinitionById = jasmine.createSpy().and.returnValue(of({ canBePurchased: true }));
    TestBed.configureTestingModule({
      imports: [AdminTestingModule],
      declarations: [ProductDetailsComponent],
      providers: [
        { provide: ProductService, useValue: { getProductById, getProductDefinitionById } },
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: { paramMap: { get: () => '5' }, queryParamMap: convertToParamMap({ store: 'OTHER' }) },
          },
        },
      ],
      schemas: [NO_ERRORS_SCHEMA],
    });
    const fixture = TestBed.createComponent(ProductDetailsComponent);
    fixture.detectChanges();
    const page: HTMLElement = fixture.nativeElement;
    expect(page.querySelector('ngx-product-form')).toBeNull();
    page.querySelector('ngx-error-state').dispatchEvent(new Event('retry'));
    fixture.detectChanges();
    // both in the store the platform admin chose
    expect(getProductById).toHaveBeenCalledWith('5', 'OTHER');
    expect(getProductDefinitionById).toHaveBeenCalledWith('5', 'OTHER');
    expect(page.querySelector('ngx-product-form')).not.toBeNull();
    expect(page.querySelector('ngx-error-state')).toBeNull();
    // the stored switch, not the one that follows the stock
    expect(fixture.componentInstance.product).toEqual({ id: 5, canBePurchased: true });
  });
});
