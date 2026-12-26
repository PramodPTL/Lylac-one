import { NO_ERRORS_SCHEMA } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { AdminTestingModule } from '../../../../../testing/admin-testing.module';
import { ConfirmService } from '../../../../shared/ui/confirm-dialog/confirm.service';
import { ProductAttributesService } from '../../services/product-attributes.service';
import { ProductService } from '../../services/product.service';
import { ProductProperties } from './product-property.component';

describe('ProductProperties', () => {
  const attributes = [
    { id: 1, attributeDisplayOnly: true, option: { code: 'form' } },
    { id: 2, attributeDisplayOnly: false, option: { code: 'pack' } },
  ];
  let deleteAttribute: jasmine.Spy;
  let answer: boolean;

  const create = (product: any) => {
    deleteAttribute = jasmine.createSpy().and.returnValue(of({}));
    TestBed.configureTestingModule({
      imports: [AdminTestingModule],
      declarations: [ProductProperties],
      providers: [
        { provide: ProductService, useValue: { getProductIdRoute: () => '5', getProductById: () => of(product) } },
        {
          provide: ProductAttributesService,
          useValue: { getListOfProductsAttributes: () => of({ attributes, recordsTotal: 2 }), deleteAttribute },
        },
        { provide: ConfirmService, useValue: { ask: () => of(answer) } },
      ],
      schemas: [NO_ERRORS_SCHEMA],
    });
    const fixture = TestBed.createComponent(ProductProperties);
    fixture.detectChanges();
    return fixture;
  };

  it('lists the display-only values and offers no "add" without a product type', () => {
    const fixture = create({ id: 5, type: null });
    expect(fixture.componentInstance.rows.map(r => r.id)).toEqual([1]);
    expect(fixture.nativeElement.querySelector('button')).toBeNull();
  });

  it('deletes only after a yes', () => {
    const fixture = create({ id: 5, type: { code: 'GENERAL' } });
    expect(fixture.nativeElement.querySelector('button')).not.toBeNull();
    answer = false;
    fixture.componentInstance.remove(attributes[0]);
    expect(deleteAttribute).not.toHaveBeenCalled();
    answer = true;
    fixture.componentInstance.remove(attributes[0]);
    expect(deleteAttribute).toHaveBeenCalledWith('5', 1);
  });
});
