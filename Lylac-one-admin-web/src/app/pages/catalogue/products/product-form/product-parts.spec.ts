import { NO_ERRORS_SCHEMA, Type } from '@angular/core';
import { fakeAsync, TestBed, tick } from '@angular/core/testing';
import { of, Subject } from 'rxjs';

import { AdminTestingModule } from '../../../../testing/admin-testing.module';
import { ProductPharmacyComponent } from '../product-pharmacy/product-pharmacy.component';
import { ProductRelationsComponent } from '../product-relations/product-relations.component';
import { ProductService } from '../services/product.service';

/** The parts of the product form that load and save on their own. */
describe('product form parts', () => {
  let products: jasmine.SpyObj<ProductService>;

  const open = <T>(part: Type<T>) => {
    TestBed.configureTestingModule({
      imports: [AdminTestingModule],
      declarations: [part],
      providers: [{ provide: ProductService, useValue: products }],
      schemas: [NO_ERRORS_SCHEMA],
    });
    const fixture = TestBed.createComponent(part);
    fixture.componentRef.setInput('productId', 5);
    fixture.componentRef.setInput('store', 'OTHER');
    fixture.detectChanges();
    return fixture;
  };

  beforeEach(() => {
    products = jasmine.createSpyObj('ProductService', ['getPharmacyDetails', 'getDrugSchedules', 'savePharmacyDetails',
      'getRelations', 'searchProducts', 'addRelation', 'removeRelation']);
    Object.values(products).forEach(spy => (spy as jasmine.Spy).and.returnValue(of([])));
  });

  it('read and save the pharmacy details in the store of the product', () => {
    const page = open(ProductPharmacyComponent).componentInstance;
    page.save();
    expect(products.getPharmacyDetails).toHaveBeenCalledOnceWith(5, 'OTHER');
    expect(products.getDrugSchedules).toHaveBeenCalledOnceWith('OTHER');
    expect(products.savePharmacyDetails).toHaveBeenCalledOnceWith(5, jasmine.any(Object), 'OTHER');
  });

  it('link products in the store of the product', fakeAsync(() => {
    const page = open(ProductRelationsComponent).componentInstance;
    const [list] = page.lists;
    const other = { id: 8, sku: 'B', name: 'Balm', published: true };
    page.search(list, 'balm');
    tick(300);
    page.add(list, other);
    page.remove(list, other);
    expect(products.getRelations.calls.allArgs()).toEqual([[5, 'RELATED_ITEM', 'OTHER'], [5, 'BUNDLED_ITEM', 'OTHER']]);
    expect(products.searchProducts).toHaveBeenCalledOnceWith('balm', 'OTHER');
    expect(products.addRelation).toHaveBeenCalledOnceWith(5, 8, 'RELATED_ITEM', 'OTHER');
    expect(products.removeRelation).toHaveBeenCalledOnceWith(5, 8, 'RELATED_ITEM', 'OTHER');
  }));

  it('stop reading when the form closes, but finish a save', () => {
    const [details, links, saving] = [new Subject<any>(), new Subject<any>(), new Subject<any>()];
    products.getPharmacyDetails.and.returnValue(details);
    products.savePharmacyDetails.and.returnValue(saving);
    products.getRelations.and.returnValue(links);
    const pharmacy = open(ProductPharmacyComponent);
    pharmacy.componentInstance.save();
    expect(details.observed).toBeTrue();
    pharmacy.destroy();
    expect([details.observed, saving.observed]).toEqual([false, true]);

    TestBed.resetTestingModule();
    const relations = open(ProductRelationsComponent);
    expect(links.observed).toBeTrue();
    relations.destroy();
    expect(links.observed).toBeFalse();
  });
});
