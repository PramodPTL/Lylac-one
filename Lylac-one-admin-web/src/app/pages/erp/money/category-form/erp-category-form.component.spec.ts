import { FormBuilder } from '@angular/forms';
import { of, throwError } from 'rxjs';

import { ErpCategoryFormComponent } from './erp-category-form.component';

describe('ErpCategoryFormComponent', () => {
  let post: jasmine.Spy;
  let form: ErpCategoryFormComponent;
  let saved: any[];

  beforeEach(() => {
    post = jasmine.createSpy('post').and.callFake((_path: string, body: any) => of({ id: 9, ...body }));
    form = new ErpCategoryFormComponent(new FormBuilder(), { postQuietly: post } as any,
      { instant: (k: string) => k } as any);
    saved = [];
    form.saved.subscribe(c => saved.push(c));
  });

  it('needs a name, and leaves the account to the API unless one is picked', () => {
    form.form.patchValue({ name: '  ' });
    form.submit();
    expect(form.wrong).toBeTrue();
    expect(post).not.toHaveBeenCalled();
    form.form.patchValue({ name: ' Fuel ' });
    form.submit();
    expect(post).toHaveBeenCalledOnceWith('/expenses/categories', { name: 'Fuel', accountId: null });
    expect(saved).toEqual([{ id: 9, name: 'Fuel', accountId: null }]);
    form.form.patchValue({ accountId: '12' });
    form.submit();
    expect(post.calls.mostRecent().args[1].accountId).toBe(12);
  });

  it('offers only active expense accounts that take entries', () => {
    form.chart = [
      { id: 1, type: 'EXPENSE', group: true, active: true }, { id: 2, type: 'EXPENSE', group: false, active: true },
      { id: 3, type: 'EXPENSE', group: false, active: false }, { id: 4, type: 'ASSET', group: false, active: true },
    ];
    expect(form.accounts.map(a => a.id)).toEqual([2]);
  });

  it('stays open with the reason when the name is taken', () => {
    post.and.returnValue(throwError(() => ({ error: { code: 'DUPLICATE_NAME', message: 'Fuel already exists' } })));
    form.form.patchValue({ name: 'fuel' });
    form.submit();
    expect(form.failure).toBe('Fuel already exists');
    expect(form.saving).toBeFalse();
    expect(saved).toEqual([]);
  });
});
