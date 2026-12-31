import { NO_ERRORS_SCHEMA } from '@angular/core';
import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { signInTestAdmin, signOutTestAdmin } from '../../../../../../testing/admin-testing';
import { AdminTestingModule } from '../../../../../testing/admin-testing.module';
import { ProductService } from '../../services/product.service';
import { PriceFormComponent } from './price-form.component';

describe('PriceFormComponent', () => {
  let component: PriceFormComponent;
  let fixture: ComponentFixture<PriceFormComponent>;
  let products: jasmine.SpyObj<ProductService>;
  let query: Record<string, string>;

  const stored = {
    id: 7,
    inventoryId: 3,
    defaultPrice: true,
    price: 100,
    discountedPrice: 80,
    discountStartDate: '2026-01-01',
    discountEndDate: '2026-02-01',
    description: { id: 1, language: 'en', name: 'DEFAULT' },
    descriptions: [{ id: 2, language: 'es', name: 'DEFAULT' }],
  };

  beforeEach(waitForAsync(() => {
    signInTestAdmin();
    query = {};
    products = jasmine.createSpyObj('ProductService', ['getProductById', 'getPrices', 'updatePrice']);
    products.getProductById.and.returnValue(of({ sku: 'PCM', description: { name: 'Paracetamol' } }));
    products.getPrices.and.returnValue(of([{ id: 8, defaultPrice: false }, stored]));
    products.updatePrice.and.returnValue(of(null));
    TestBed.configureTestingModule({
      imports: [AdminTestingModule],
      declarations: [PriceFormComponent],
      providers: [
        { provide: ProductService, useValue: products },
        {
          provide: ActivatedRoute,
          useFactory: () => ({ snapshot: { paramMap: { get: () => '5' }, queryParamMap: convertToParamMap(query) } }),
        },
      ],
      schemas: [NO_ERRORS_SCHEMA],
    }).compileComponents();
  }));

  afterEach(() => signOutTestAdmin());

  const create = () => {
    fixture = TestBed.createComponent(PriceFormComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  };

  it('shows the stored default price and its sale', () => {
    create();
    expect(products.getPrices).toHaveBeenCalledWith('PCM', 'TEST_STORE');
    expect(component.form.getRawValue()).toEqual({
      price: 100,
      discountedPrice: 80,
      discountStartDate: '2026-01-01',
      discountEndDate: '2026-02-01',
    });
  });

  it('edits that price, keeping every description', () => {
    create();
    component.form.patchValue({ discountedPrice: 70 });
    component.save();
    expect(products.updatePrice).toHaveBeenCalledWith('PCM', 3, 7, {
      price: 100,
      discountedPrice: 70,
      discountStartDate: '2026-01-01',
      discountEndDate: '2026-02-01',
      defaultPrice: true,
      descriptions: [stored.description, ...stored.descriptions],
    }, 'TEST_STORE');
  });

  it('works on the store the platform admin chose', () => {
    query = { store: 'OTHER' };
    create();
    component.save();
    expect(products.getProductById).toHaveBeenCalledOnceWith('5', 'OTHER');
    expect(products.getPrices).toHaveBeenCalledWith('PCM', 'OTHER');
    expect(products.updatePrice.calls.mostRecent().args[4]).toBe('OTHER');
  });

  it('ends the sale, dates included, when the sale price is emptied', () => {
    create();
    component.form.patchValue({ discountedPrice: null });
    component.save();
    const sent = products.updatePrice.calls.mostRecent().args[3];
    expect([sent.discountedPrice, sent.discountStartDate, sent.discountEndDate]).toEqual([null, null, null]);
    expect(component.form.value.discountEndDate).toBe('');
  });

  it('refuses a sale that is not cheaper or whose dates would never apply', () => {
    create();
    const cases = [
      [{ discountedPrice: 100 }, 'saleTooHigh'],
      [{ discountEndDate: '' }, 'endRequired'],
      [{ discountEndDate: '2026-01-01' }, 'endBeforeStart'],
    ] as const;
    for (const [change, error] of cases) {
      component.form.reset({
        price: 100,
        discountedPrice: 80,
        discountStartDate: '2026-01-01',
        discountEndDate: '2026-02-01',
      });
      component.form.patchValue(change);
      component.save();
      expect(component.form.errors).toEqual({ [error]: true });
    }
    expect(products.updatePrice).not.toHaveBeenCalled();
  });

  it('says when a save fails', () => {
    products.updatePrice.and.returnValue(throwError(() => new Error('refused')));
    const toastr = spyOn(TestBed.inject(ToastrService), 'error');
    create();
    component.save();
    expect(toastr).toHaveBeenCalled();
    expect(component.saving).toBeFalse();
  });

  it('cannot save when the price did not load', () => {
    products.getPrices.and.returnValue(throwError(() => new Error('down')));
    create();
    component.form.patchValue({ price: 10 });
    component.save();
    expect(component.loaded).toBeFalse();
    expect(products.updatePrice).not.toHaveBeenCalled();
  });
});
