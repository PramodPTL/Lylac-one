import { FormBuilder } from '@angular/forms';
import { of, throwError } from 'rxjs';

import { ErpAdjustFormComponent } from './erp-adjust-form.component';

describe('ErpAdjustFormComponent', () => {
  const batch = { id: 7, productId: 3, batchNo: 'B1', onHand: 10, reserved: 2 };
  let post: jasmine.Spy;
  let get: jasmine.Spy;
  let form: ErpAdjustFormComponent;
  let saved: number[];

  beforeEach(() => {
    post = jasmine.createSpy('post').and.returnValue(of({ onHandAfter: 7 }));
    get = jasmine.createSpy('get').and.returnValue(of([{ ...batch, onHand: 6 }]));
    form = new ErpAdjustFormComponent(new FormBuilder(), { postQuietly: post, getQuietly: get } as any,
      { instant: (k: string) => k } as any);
    form.batch = batch;
    saved = [];
    form.saved.subscribe(n => saved.push(n));
  });

  it('shows what will be left, and never offers to go below what online orders hold', () => {
    expect(form.after).toBeNull();
    form.form.patchValue({ quantity: 3 });
    expect(form.after).toBe(7);
    form.form.patchValue({ direction: 'more' });
    expect(form.after).toBe(13);
    form.form.patchValue({ direction: 'less', quantity: 8 });
    expect([form.tooMany, form.after]).toEqual([false, 2]);
    form.form.patchValue({ quantity: 9 });
    expect([form.tooMany, form.after]).toEqual([true, null]);
    form.form.patchValue({ quantity: 1.5 });
    expect(form.after).toBeNull();
  });

  it('needs a quantity and a reason, then sends the change with the stock that was seen', () => {
    form.submit();
    form.form.patchValue({ quantity: 3 });
    form.submit();
    expect(form.wrong('reason')).toBeTrue();
    expect(post).not.toHaveBeenCalled();
    form.form.patchValue({ reason: 'DAMAGE', note: ' Broken ' });
    form.submit();
    const [path, body] = post.calls.mostRecent().args;
    expect(path).toBe('/inventory/adjustments');
    expect(body).toEqual(jasmine.objectContaining({
      batchId: 7, quantity: -3, reasonCode: 'DAMAGE', note: 'Broken', expectedOnHand: 10,
    }));
    expect(saved).toEqual([7]);
  });

  it('asks for the input tax credit of opening stock and sends the change again under the same key', () => {
    post.and.returnValues(throwError(() => ({ status: 409, error: { code: 'ITC_NEEDED' } })), of({ onHandAfter: 7 }));
    const answers = ['1.20', '1.20', '0'];
    spyOn(window, 'prompt').and.callFake(() => answers.shift());
    form.form.patchValue({ quantity: 3, reason: 'DAMAGE' });
    form.submit();
    const [first, second] = post.calls.allArgs().map(a => a[1]);
    expect(first.openingItc).toBeNull();
    expect(second.openingItc).toEqual({ cgst: 1.2, sgst: 1.2, igst: 0 });
    expect(second.idempotencyKey).toBe(first.idempotencyKey);
    expect(saved).toEqual([7]);
  });

  it('repeats a failed change under the same key, and another change under a new one', () => {
    post.and.returnValue(throwError(() => ({ status: 0 })));
    form.form.patchValue({ quantity: 3, reason: 'OTHER' });
    form.submit();
    form.submit();
    form.form.patchValue({ quantity: 4 });
    form.submit();
    const keys = post.calls.allArgs().map(a => a[1].idempotencyKey);
    expect(keys[0]).toBe(keys[1]);
    expect(keys[2]).not.toBe(keys[0]);
    expect([form.failure, saved.length]).toEqual(['ERP.FAILED', 0]);
  });

  it('shows the new quantity when the stock has moved', () => {
    post.and.returnValue(throwError(() => ({ error: { code: 'STOCK_CHANGED', message: 'Now 6' } })));
    form.form.patchValue({ quantity: 3, reason: 'OTHER' });
    form.submit();
    expect([form.failure, form.batch.onHand, form.after]).toEqual(['Now 6', 6, 3]);
  });
  it('shows the batch in strips and loose tablets, and takes the quantity from the pack field', () => {
    form.batch = { ...batch, onHand: 25, reserved: 0, baseUnit: 'TABLET', packs: [{ unitCode: 'STRIP', factor: 10 }] };
    expect(form.units(form.batch.onHand)).toBe('2 STRIP + 5 TABLET (25)');
    form.quantityTyped(12);
    expect([form.form.value.quantity, form.after, form.units(form.after)]).toEqual([12, 13, '1 STRIP + 3 TABLET (13)']);
    form.quantityTyped(0);
    expect(form.after).toBeNull();
  });
});
