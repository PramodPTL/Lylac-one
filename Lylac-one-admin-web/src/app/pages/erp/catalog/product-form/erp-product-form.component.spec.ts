import { FormBuilder } from '@angular/forms';
import { of, throwError } from 'rxjs';

import { ErpProductFormComponent, skuFrom } from './erp-product-form.component';

describe('ErpProductFormComponent', () => {
  let form: ErpProductFormComponent;
  let similar: any[];
  let post: jasmine.Spy;
  let saved: any[];

  beforeEach(() => {
    similar = [];
    saved = [];
    post = jasmine.createSpy('post').and.returnValue(of({ productId: 9, name: 'Dolo 650' }));
    form = new ErpProductFormComponent(new FormBuilder(),
      { getQuietly: () => of(similar), postQuietly: post } as any, { instant: (k: string) => k } as any);
    form.saved.subscribe(p => saved.push(p));
    form.name = ' Dolo 650 ';
    form.ngOnInit();
  });

  const fill = () => form.form.patchValue({ shopPrice: 2.27, gstRate: 12 });

  it('starts with the typed name and a code made from it, until the user writes a code', () => {
    expect(form.form.value.name).toBe('Dolo 650');
    expect(form.form.value.sku).toBe('DOLO-650');
    expect(form.form.dirty).toBeFalse();
    form.form.controls.name.setValue('Dolo 500');
    expect(form.form.value.sku).toBe('DOLO-500');
    form.form.controls.sku.setValue('D5');
    form.form.controls.sku.markAsDirty();
    form.form.controls.name.setValue('Dolo');
    expect(form.form.value.sku).toBe('D5');
    expect(skuFrom('डोलो')).toBe('');
  });

  it('is not sent until what is needed is there, and every pack has a size', () => {
    form.submit();
    expect(post).not.toHaveBeenCalled();
    fill();
    form.setup.packs[0].holds = null;
    form.submit();
    expect(form.packWrong).toBeTrue();
    expect(post).not.toHaveBeenCalled();
    form.setup.packs[0].holds = 15;
    form.submit();
    expect(post.calls.mostRecent().args[0]).toBe('/catalog/products');
    expect(post.calls.mostRecent().args[1]).toEqual(jasmine.objectContaining({
      name: 'Dolo 650', sku: 'DOLO-650', shopPrice: 2.27, gstRate: 12, hsnCode: null, baseUnit: 'TABLET',
      looseSaleAllowed: false, contentQuantity: null,
      packs: [{ unitCode: 'STRIP', factor: 15, barcode: null, sellable: true },
        { unitCode: 'BOX', contains: { unit: 'STRIP', quantity: 10 }, barcode: null, sellable: true }],
    }));
    expect(saved.length).toBe(1);
  });

  it('sends a syrup with its content and no pack', () => {
    fill();
    form.setup = { baseUnit: 'BOTTLE', contentQuantity: 100, contentUnit: 'ML', looseSaleAllowed: false, packs: [] };
    form.submit();
    expect(post.calls.mostRecent().args[1]).toEqual(jasmine.objectContaining(
      { baseUnit: 'BOTTLE', contentQuantity: 100, contentUnit: 'ML', packs: [] }));
  });

  it('warns about similar products once, and again when the name changes', () => {
    fill();
    similar = [{ productId: 1, name: 'Dolo-650 Tablet' }];
    form.submit();
    expect(post).not.toHaveBeenCalled();
    expect(form.warning).toBeTrue();
    form.form.controls.name.setValue('Dolo 650 mg');
    expect(form.warning).toBeFalse();
    form.submit();
    expect(post).not.toHaveBeenCalled();
    form.submit();
    expect(post).toHaveBeenCalledTimes(1);
  });

  it('keeps what was typed and says why when the product is refused', () => {
    fill();
    post.and.returnValue(throwError(() => ({ error: { message: 'SKU taken' } })));
    form.submit();
    expect(form.failure).toBe('SKU taken');
    expect(form.saving).toBeFalse();
    expect(form.form.value.shopPrice).toBe(2.27);
    expect(saved).toEqual([]);
  });

  it('asks for the shop price of one online unit: the strip, else the smallest pack sold, else the base unit', () => {
    expect(form.priceUnit).toBe('STRIP');
    form.setup.packs[0].sellable = false;
    expect(form.priceUnit).toBe('BOX');
    form.setup.packs = [];
    form.setup.baseUnit = 'BOTTLE';
    expect(form.priceUnit).toBe('BOTTLE');
  });

  it('keeps a barcode to the 40 characters its column holds', () => {
    form.form.patchValue({ barcode: '1'.repeat(41) });
    expect(form.form.controls.barcode.valid).toBeFalse();
    form.form.patchValue({ barcode: '1'.repeat(40) });
    expect(form.form.controls.barcode.valid).toBeTrue();
  });
});
