import { TestBed } from '@angular/core/testing';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';
import { ConfigService } from '../../../shared/services/config.service';
import { ManufactureService } from '../../../shared/services/manufacture.service';
import { BrandService } from '../../brands/services/brand.service';
import { CategoryService } from '../../categories/services/category.service';
import { ProductImageService } from '../services/product-image.service';
import { ProductService } from '../services/product.service';
import { ProductEditorComponent } from './product-editor.component';

const stored = () => ({
  id: 5, sku: 'DOLO650', visible: true, shipeable: true, virtual: false, canBePurchased: true, sortOrder: 3,
  dateAvailable: '2026-12-01', type: { code: 'GENERAL' },
  manufacturer: { code: 'micro', description: { name: 'Micro' } },
  categories: [{ id: 1, code: 'fever' }, { id: 9, code: 'tablets' }], images: [], inventory: { quantity: 7 },
  descriptions: [
    { language: 'es', name: 'Dolo ES', friendlyUrl: 'dolo-es', description: '<p>es</p>' },
    { language: 'en', name: 'Dolo', friendlyUrl: 'dolo', description: '<p>en</p>' },
  ],
});
const PRICE = {
  id: 11, inventoryId: 21, defaultPrice: true, price: 32, discountedPrice: 30, discountEndDate: '2027-01-31',
  description: { language: 'en', name: 'DEFAULT' }, descriptions: [],
};

describe('ProductEditorComponent', () => {
  let products: jasmine.SpyObj<ProductService>;
  let brands: jasmine.SpyObj<BrandService>;
  let images: jasmine.SpyObj<ProductImageService>;

  const open = (productId: number | null, store?: string) => {
    signInTestAdmin({ isAdmin: true });
    localStorage.setItem('lang', 'en');
    products = jasmine.createSpyObj('ProductService', {
      getProductDefinitionById: of(stored()), getPrices: of([PRICE]), updatePrice: of(null),
      getPharmacyDetails: of({ saved: true, prescriptionRequired: false, drugSchedule: 'OTC', hsnCode: '3004' }),
      savePharmacyDetails: of(null), getDrugSchedules: of(['OTC', 'H']), checkProductSku: of({ exists: false }),
      createProduct: of({ id: 77 }), updateProduct: of(null), removeProductFromCategory: of(null),
    });
    brands = jasmine.createSpyObj('BrandService', { createBrand: of({ id: 1 }) });
    images = jasmine.createSpyObj('ProductImageService', { createImage: of(null) });
    const categories = [{ id: 1 }, { id: 2 }];
    const languages = [{ code: 'en' }, { code: 'es' }];
    const makers = [{ code: 'micro' }, { code: 'abbott' }];
    TestBed.configureTestingModule(adminTestingModule(ProductEditorComponent, {
      providers: [
        { provide: ProductService, useValue: products },
        { provide: BrandService, useValue: brands },
        { provide: ProductImageService, useValue: images },
        { provide: ManufactureService, useValue: { getManufacturers: () => of(makers) } },
        { provide: CategoryService, useValue: { getListOfCategories: () => of({ categories }) } },
        { provide: ConfigService, useValue: { getListOfSupportedLanguages: () => of(languages) } },
        { provide: ToastrService, useValue: jasmine.createSpyObj('ToastrService', ['success']) },
      ],
    }));
    const fixture = TestBed.createComponent(ProductEditorComponent);
    fixture.componentInstance.productId = productId;
    fixture.componentInstance.store = store;
    fixture.detectChanges();
    const editor = fixture.componentInstance;
    let saved = 0;
    editor.saved.subscribe(() => saved++);
    const type = (values: Record<string, any>) => Object.entries(values).forEach(([name, value]) => {
      editor.form.get(name).setValue(value);
      editor.form.get(name).markAsDirty();
    });
    return { editor, type, savedTimes: () => saved };
  };

  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
    localStorage.removeItem('lang');
  });

  const NEW = { name: 'Crocin 500', sku: 'CROCIN', brand: 'abbott', category: '2', price: 28, quantity: 10 };

  it('links to the full editor only in the signed-in store, the one that editor works in', () => {
    expect(open(null, 'OTHER').editor.hasFullEditor).toBeFalse();
    TestBed.resetTestingModule();
    expect(open(null, 'TEST_STORE').editor.hasFullEditor).toBeTrue();
    TestBed.resetTestingModule();
    expect(open(null).editor.hasFullEditor).toBeTrue();
  });

  it('adds a product in every language of the store', () => {
    const { editor, type, savedTimes } = open(null, 'OTHER');
    type(NEW);
    editor.save();
    const [body, store] = products.createProduct.calls.mostRecent().args;
    expect(store).toBe('OTHER');
    expect(body).toEqual(jasmine.objectContaining({
      sku: 'CROCIN', identifier: 'CROCIN', manufacturer: 'abbott', price: 28, quantity: 10, categories: [{ id: 2 }],
    }));
    expect(body.descriptions.map((one: any) => [one.language, one.name, one.friendlyUrl]))
      .toEqual([['en', 'Crocin 500', 'crocin-500'], ['es', 'Crocin 500', 'crocin-500']]);
    // nothing was said about a prescription, so nothing is recorded about it
    expect(products.savePharmacyDetails).not.toHaveBeenCalled();
    expect(savedTimes()).toBe(1);
  });

  it('creates a new brand first, and only once', () => {
    const { editor, type } = open(null);
    type({ ...NEW, brand: '+', brandName: 'Sun Pharma' });
    products.createProduct.and.returnValue(throwError(() => ({ status: 500 })));
    editor.save();
    expect(editor.failedParts).toEqual(['PRODUCT']);
    products.createProduct.and.returnValue(of({ id: 77 }));
    editor.save();
    expect(brands.createBrand).toHaveBeenCalledTimes(1);
    expect(products.createProduct.calls.mostRecent().args[0].manufacturer).toBe('sun-pharma');
  });

  it('says which part failed and sends only that part again, never a second product', () => {
    const { editor, type, savedTimes } = open(null);
    type({ ...NEW, prescription: 'yes', schedule: 'H', image: new File(['x'], 'a.png', { type: 'image/png' }) });
    images.createImage.and.returnValue(throwError(() => ({ status: 500 })));
    editor.save();
    expect([editor.failedParts, editor.stored, editor.form.dirty, savedTimes()]).toEqual([['IMAGE'], true, true, 0]);
    expect(products.savePharmacyDetails.calls.mostRecent().args[1])
      .toEqual(jasmine.objectContaining({ prescriptionRequired: true, drugSchedule: 'H' }));

    images.createImage.and.returnValue(of(null));
    editor.save();
    expect([editor.failedParts, savedTimes()]).toEqual([[], 1]);
    expect(products.createProduct).toHaveBeenCalledTimes(1);
    expect(products.savePharmacyDetails).toHaveBeenCalledTimes(1);
    expect(images.createImage.calls.mostRecent().args[0]).toBe(77);
  });

  it('does not add a product whose code is taken', () => {
    const { editor, type } = open(null);
    type(NEW);
    products.checkProductSku.and.returnValue(of({ exists: true }));
    editor.save();
    expect(products.createProduct).not.toHaveBeenCalled();
    expect(editor.form.controls.sku.errors).toEqual({ taken: true });
  });

  it('keeps what the drawer does not show, and the stock of this moment', () => {
    const { editor, type } = open(5);
    products.getProductDefinitionById.and.returnValue(of({ ...stored(), inventory: { quantity: 4 } }));
    type({ name: 'Dolo 650' });
    editor.save();
    const [id, body] = products.updateProduct.calls.mostRecent().args;
    expect(id).toBe(5);
    expect(body).toEqual(jasmine.objectContaining({
      quantity: 4, price: 32, sortOrder: 3, type: 'GENERAL', dateAvailable: '2026-12-01', manufacturer: 'micro',
      categories: [],
    }));
    expect(body.descriptions.map((one: any) => [one.name, one.friendlyUrl, one.description]))
      .toEqual([['Dolo ES', 'dolo-es', '<p>es</p>'], ['Dolo 650', 'dolo', '<p>en</p>']]);
    expect(products.updatePrice).not.toHaveBeenCalled();
    expect(products.savePharmacyDetails).not.toHaveBeenCalled();
  });

  it('moves the product out of its old category', () => {
    const { editor, type } = open(5);
    type({ category: '2' });
    editor.save();
    expect(products.updateProduct.calls.mostRecent().args[1].categories).toEqual([{ id: 2 }]);
    expect(products.removeProductFromCategory).toHaveBeenCalledOnceWith(5, 1, undefined);
    expect(editor.otherCategories).toBe('tablets');
  });

  it('changes only the discount and keeps its dates', () => {
    const { editor, type } = open(5);
    type({ discountedPrice: 40 });
    editor.save();
    expect(products.updatePrice).not.toHaveBeenCalled();
    type({ discountedPrice: 25 });
    editor.save();
    expect(products.updateProduct).not.toHaveBeenCalled();
    expect(products.updatePrice.calls.mostRecent().args.slice(0, 4)).toEqual(['DOLO650', 21, 11,
      jasmine.objectContaining({ price: 32, discountedPrice: 25, discountEndDate: '2027-01-31', defaultPrice: true })]);
  });

  it('sends back the pharmacy details it does not show', () => {
    const { editor, type } = open(5);
    expect(editor.promotable).toBeTrue();
    type({ schedule: 'H' });
    expect(editor.promotable).toBeFalse();
    editor.save();
    expect(products.savePharmacyDetails.calls.mostRecent().args[1])
      .toEqual(jasmine.objectContaining({ prescriptionRequired: false, drugSchedule: 'H', hsnCode: '3004' }));
  });
});
