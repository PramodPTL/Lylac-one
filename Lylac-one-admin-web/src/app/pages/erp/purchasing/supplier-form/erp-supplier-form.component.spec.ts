import { FormBuilder } from '@angular/forms';
import { of } from 'rxjs';

import { ErpSupplierFormComponent, similarSuppliers } from './erp-supplier-form.component';

describe('ErpSupplierFormComponent', () => {
  const mahaveer = { id: 1, name: 'Mahaveer Distributors', gstin: '08AAACM1234K1Z5' };

  it('finds a likely duplicate by GSTIN or name', () => {
    const all = [mahaveer, { id: 2, name: 'Sun Agency' }];
    expect(similarSuppliers(all, 'mahaveer  distributors.', '')).toEqual([mahaveer]);
    expect(similarSuppliers(all, 'Mahaveer', '')).toEqual([mahaveer]);
    expect(similarSuppliers(all, 'Another', '08aaacm1234k1z5')).toEqual([mahaveer]);
    expect(similarSuppliers(all, 'Jodhpur Medical', '')).toEqual([]);
    expect(similarSuppliers(all, '', '')).toEqual([]);
  });

  it('warns before adding, then adds when asked again', () => {
    const post = jasmine.createSpy('post').and.returnValue(of({ id: 3, name: 'Mahaveer' }));
    const form = new ErpSupplierFormComponent(new FormBuilder(),
      { getQuietly: () => of([mahaveer]), postQuietly: post } as any, { instant: (k: string) => k } as any);
    const saved: any[] = [];
    form.saved.subscribe(s => saved.push(s));
    form.name = 'Mahaveer';
    form.ngOnInit();
    form.submit();
    expect(form.warning).toBeTrue();
    expect(post).not.toHaveBeenCalled();
    form.submit();
    expect(post).toHaveBeenCalledTimes(1);
    expect(saved).toEqual([{ id: 3, name: 'Mahaveer' }]);
  });
});
