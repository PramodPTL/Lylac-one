import { FormBuilder } from '@angular/forms';
import { of, throwError } from 'rxjs';

import { ErpProductFormComponent, skuFrom } from './erp-product-form.component';

describe('ErpProductFormComponent', () => {
  let form: ErpProductFormComponent;
  let similar: any[];
  let post: jasmine.Spy;
  let saved: any[];
  let classes: any[];
  let registration: any;
  let suggestion: any;

  const make = () => {
    form = new ErpProductFormComponent(new FormBuilder(), {
      getQuietly: (path: string) => of(path === '/gst/tax-classes' ? classes
        : path === '/gst/registration' ? registration
          : path === '/gst/tax-classes/suggest' ? suggestion : similar),
      postQuietly: post,
    } as any, { instant: (k: string) => k } as any);
    form.saved.subscribe(p => saved.push(p));
    form.name = ' Dolo 650 ';
    form.ngOnInit();
  };

  beforeEach(() => {
    similar = [];
    saved = [];
    classes = [];
    registration = { gstScheme: 'UNREGISTERED' };
    suggestion = {};
    post = jasmine.createSpy('post').and.returnValue(of({ productId: 9, name: 'Dolo 650' }));
    make();
  });

  const fill = () => form.form.patchValue({ price: 2.27, gstRate: 12 });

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

  it('is not sent until what is needed is there, and a pack is whole', () => {
    form.submit();
    expect(post).not.toHaveBeenCalled();
    fill();
    form.form.patchValue({ packUnit: 'STRIP' });
    form.submit();
    expect(form.packWrong).toBeTrue();
    expect(post).not.toHaveBeenCalled();
    form.form.patchValue({ packSize: 15 });
    form.submit();
    expect(post.calls.mostRecent().args[0]).toBe('/catalog/products');
    expect(post.calls.mostRecent().args[1]).toEqual(jasmine.objectContaining(
      { name: 'Dolo 650', sku: 'DOLO-650', price: 2.27, gstRate: 12, packUnit: 'STRIP', packSize: 15, hsnCode: null }));
    expect(saved.length).toBe(1);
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
    expect(form.form.value.price).toBe(2.27);
    expect(saved).toEqual([]);
  });

  describe('with the platform\'s tax classes (GST fix plan phase 2)', () => {
    beforeEach(() => {
      classes = [
        { id: 4, code: 'MED_STD', name: 'Medicine, standard', current: { rate: 5, category: 'TAXABLE' } },
        { id: 7, code: 'MED_NIL', name: 'Medicine, nil-rated list', current: { rate: 0, category: 'NIL' } },
      ];
      registration = { gstScheme: 'REGULAR' };
      make();
    });

    it('asks for a class and an HSN code instead of a rate', () => {
      form.form.patchValue({ price: 105 });
      form.submit();
      expect(post).not.toHaveBeenCalled();
      expect(form.form.controls.taxClassId.invalid).toBeTrue();
      expect(form.form.controls.hsnCode.invalid).toBeTrue();
      form.form.patchValue({ taxClassId: 4, hsnCode: '30049099' });
      form.submit();
      expect(post.calls.mostRecent().args[1]).toEqual(jasmine.objectContaining(
        { taxClassId: 4, gstRate: 5, hsnCode: '30049099' }));
    });

    it('shows the price split at the chosen class\'s rate', () => {
      form.form.patchValue({ price: 105, taxClassId: 4 });
      expect(form.split).toEqual({ taxable: 100, gst: 5 });
      form.form.patchValue({ taxClassId: 7 });
      expect(form.split).toEqual({ taxable: 105, gst: 0 });
    });

    it('suggests a class from the HSN code but never chooses it by itself', () => {
      suggestion = { taxClassId: 7, name: 'Medicine, nil-rated list' };
      form.form.controls.hsnCode.setValue('30049099');
      expect(form.suggested.taxClassId).toBe(7);
      expect(form.form.value.taxClassId).toBeNull();
      form.useSuggested();
      expect(form.form.value.taxClassId).toBe(7);
    });
  });
});
