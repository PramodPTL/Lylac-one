import { NO_ERRORS_SCHEMA } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { UntypedFormBuilder } from '@angular/forms';
import { Router } from '@angular/router';
import { QuillModule } from 'ngx-quill';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';
import { AdminTestingModule } from '../../../../testing/admin-testing.module';
import { ConfigService } from '../../../shared/services/config.service';
import { ManufactureService } from '../../../shared/services/manufacture.service';
import { ProductService } from '../services/product.service';
import { ProductFormComponent } from './product-form.component';

describe('ProductFormComponent', () => {
  it('starts a new product as visible', () => {
    const component = Object.create(ProductFormComponent.prototype);
    component.fb = new UntypedFormBuilder();
    component.createForm();
    expect(component.form.value.visible).toBeTrue();
  });

  it('accepts a SKU with a hyphen or underscore, and refuses spaces and symbols', () => {
    const component = Object.create(ProductFormComponent.prototype);
    component.fb = new UntypedFormBuilder();
    component.createForm();
    const sku = component.form.get('sku');
    for (const [value, valid] of [['PCM-500_A', true], ['PCM 500', false], ['PCM/500', false]] as const) {
      sku.setValue(value);
      expect(sku.valid).withContext(value).toBe(valid);
    }
  });

  describe('on screen', () => {
    const stored = {
      id: 5, sku: 'DOLO', visible: false, canBePurchased: true, dateAvailable: '2026-03-04',
      price: 30, quantity: 7, sortOrder: 2,
      manufacturer: { code: 'micro' }, type: { code: 'GENERAL', description: null },
      productSpecifications: { weight: 1.5 },
      descriptions: [
        { language: 'en', name: 'Dolo', friendlyUrl: 'dolo', highlights: 'Fever', title: '' },
        { language: 'es', name: 'Dolo ES', friendlyUrl: 'dolo-es', highlights: null, title: null },
      ],
    };
    let products: jasmine.SpyObj<ProductService>;
    let fixture: ComponentFixture<ProductFormComponent>;
    let component: ProductFormComponent;
    let navigate: jasmine.Spy;

    const create = (product: any) => {
      fixture = TestBed.createComponent(ProductFormComponent);
      component = fixture.componentInstance;
      component.product = product;
      fixture.detectChanges();
    };

    afterEach(() => signOutTestAdmin());

    beforeEach(() => {
      signInTestAdmin();
      products = jasmine.createSpyObj('ProductService',
        ['getProductTypes', 'checkProductSku', 'updateProduct', 'createProduct']);
      products.getProductTypes.and.returnValue(of({ list: [] }));
      products.updateProduct.and.returnValue(of({}));
      products.createProduct.and.returnValue(of({ id: 9 }));
      TestBed.configureTestingModule({
        imports: [AdminTestingModule, QuillModule],
        declarations: [ProductFormComponent],
        providers: [
          { provide: ProductService, useValue: products },
          { provide: ManufactureService, useValue: { getManufacturers: () => of([{ code: 'micro' }]) } },
          {
            provide: ConfigService,
            useValue: { getListOfSupportedLanguages: () => of([{ code: 'en' }, { code: 'es' }]) },
          },
        ],
        schemas: [NO_ERRORS_SCHEMA],
      });
      navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    });

    it('sends every field back, with empty texts taken from the other language and the title from the name', () => {
      create(stored);
      expect(component.productTypes).toEqual([{ value: 'GENERAL', label: 'GENERAL' }]);
      component.save();
      const [id, body] = products.updateProduct.calls.mostRecent().args as any[];
      expect(id).toBe(5);
      expect(body).toEqual(jasmine.objectContaining({
        sku: 'DOLO', visible: false, canBePurchased: true, dateAvailable: '2026-03-04',
        manufacturer: 'micro', type: 'GENERAL',
        price: 30, quantity: 7, sortOrder: 2,
      }));
      expect(body.descriptions.map(d => [d.language, d.name, d.highlights, d.title])).toEqual([
        ['en', 'Dolo', 'Fever', 'Dolo'], ['es', 'Dolo ES', 'Fever', 'Dolo ES'],
      ]);
      expect(navigate).not.toHaveBeenCalled();
    });

    it('works in the store the platform admin chose', () => {
      sessionStorage.setItem('chosenStore', 'OTHER');
      products.checkProductSku.and.returnValue(of({ exists: false }));
      create(stored);
      expect(products.getProductTypes).toHaveBeenCalledOnceWith('OTHER');
      component.form.patchValue({ sku: 'DOLO2' });
      component.checkSku();
      expect(products.checkProductSku).toHaveBeenCalledOnceWith('DOLO2', 'OTHER');
      component.save();
      expect(products.updateProduct).toHaveBeenCalledOnceWith(5, jasmine.any(Object), 'OTHER');
    });

    it('opens the language that misses a needed text instead of saving', () => {
      create(stored);
      component.language = 'en';
      component.descriptions.at(1).patchValue({ name: ' ' });
      component.save();
      expect(products.updateProduct).not.toHaveBeenCalled();
      expect(component.language).toBe('es');
    });

    it('refuses a SKU that another product has, but not its own', () => {
      products.checkProductSku.and.returnValue(of({ exists: true }));
      create(stored);
      component.checkSku();
      expect(products.checkProductSku).not.toHaveBeenCalled();
      component.form.patchValue({ sku: 'TAKEN' });
      component.checkSku();
      expect(component.form.controls.sku.errors).toEqual({ taken: true });
      component.save();
      expect(products.updateProduct).not.toHaveBeenCalled();
    });

    it('stays on the form when the save fails', () => {
      const error = spyOn(TestBed.inject(ToastrService), 'error');
      products.createProduct.and.returnValue(throwError(() => ({ error: null })));
      create({});
      component.form.patchValue({ sku: 'NEW', manufacturer: 'micro', price: 10, quantity: 1 });
      component.descriptions.controls.forEach((d, i) => {
        d.patchValue({ name: 'New medicine' });
        component.changeName(i);
      });
      component.save();
      expect(products.createProduct).toHaveBeenCalled();
      expect(error).toHaveBeenCalled();
      expect(component.saving).toBeFalse();
      expect(navigate).not.toHaveBeenCalled();
    });
  });
});
