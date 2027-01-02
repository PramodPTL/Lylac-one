import { FormBuilder } from '@angular/forms';
import { of, throwError } from 'rxjs';

import { ErpMedicineFormComponent } from './erp-medicine-form.component';
import { ErpMedicineLoadComponent } from './erp-medicine-load.component';
import { ErpPlatformMedicinesComponent } from './erp-platform-medicines.component';

describe('Lylac-One medicine list screen', () => {
  const translate = { instant: (k: string) => k, currentLang: 'en' } as any;
  let erp: any;
  let toastr: any;
  const dolo = { id: 4, name: 'Dolo 650', status: 'ACTIVE', baseUnit: 'TABLET', gstRate: 5, packs: [] };

  beforeEach(() => {
    toastr = { success: jasmine.createSpy('success'), error: jasmine.createSpy('error') };
    erp = {
      getQuietly: (path: string) => of(path === '/platform/me' ? { permissions: ['platform.products.manage'] } : []),
      getPage: jasmine.createSpy('getPage').and.returnValue(of({ items: [dolo], total: 1 })),
      putQuietly: jasmine.createSpy('put').and.returnValue(of(dolo)),
      postQuietly: jasmine.createSpy('post').and.returnValue(of(dolo)),
    };
  });

  const opened = () => {
    const screen = new ErpPlatformMedicinesComponent(erp, toastr, translate);
    screen.ngOnInit();
    return screen;
  };

  it('filters by status, and only who may write sees the buttons', () => {
    const screen = opened();
    screen.list.setFilters({ status: 'RETIRED' });
    expect(erp.getPage.calls.mostRecent().args[1].status).toBe('RETIRED');
    expect(screen.list.rows[0]).toEqual(jasmine.objectContaining({ units: 'TABLET', gst: '5%' }));
    expect(screen.actions.filter(a => a.when(screen.list.rows[0])).map(a => a.id)).toEqual(['edit', 'retire']);

    erp.getQuietly = () => of({ permissions: [] });
    const reader = opened();
    expect(reader.actions.filter(a => a.when(reader.list.rows[0]))).toEqual([]);
  });

  it('retires a medicine without losing what it holds', () => {
    const screen = opened();
    screen.onAction({ action: 'retire', row: screen.list.rows[0] });
    expect(erp.putQuietly).toHaveBeenCalledWith('/platform/products/4', { ...dolo, status: 'RETIRED' });
  });

  it('changes the medicine it opened, and shows why the API refused it', () => {
    const form = new ErpMedicineFormComponent(new FormBuilder(), erp, translate);
    form.medicine = dolo as any;
    form.ngOnInit();
    form.form.patchValue({ strength: '650 mg' });
    form.submit();
    expect(erp.putQuietly.calls.mostRecent().args[0]).toBe('/platform/products/4');
    expect(erp.putQuietly.calls.mostRecent().args[1])
      .toEqual(jasmine.objectContaining({ strength: '650 mg', baseUnit: 'TABLET' }));

    erp.putQuietly.and.returnValue(throwError(() => ({ error: { message: 'Dolo 650 is already in the list' } })));
    form.submit();
    expect(form.failure).toBe('Dolo 650 is already in the list');
    expect(form.saving).toBeFalse();
  });

  it('checks a file before it saves anything', () => {
    const line = (n: number, outcome: string, message: string = null) => ({ line: n, name: 'M' + n, outcome, message });
    erp.postQuietly.and.returnValue(of([line(1, 'ADDED'), line(2, 'SKIPPED'), line(3, 'REFUSED', 'HSN')]));
    const load = new ErpMedicineLoadComponent(erp, translate);
    let done = 0;
    load.loaded.subscribe(() => done++);

    load.check('name\nM1\nM2\nM3');
    expect(erp.postQuietly.calls.mostRecent().args[1].check).toBeTrue();
    expect([load.added, load.skipped, load.refused.length]).toEqual([1, 1, 1]);
    expect(load.refused[0].line).toBe(4, 'the row in the file, under its header');
    expect(done).toBe(0);

    load.save();
    expect(erp.postQuietly.calls.mostRecent().args[1].check).toBeFalse();
    expect(done).toBe(1);
  });

  it('does not send a file without a name column or without medicines', () => {
    const load = new ErpMedicineLoadComponent(erp, translate);
    load.check('a,b\n1,2');
    expect(load.failure).toBe('ERP.MED.NO_HEADER');
    load.check('name\n');
    expect(load.failure).toBe('ERP.MED.NO_LINES');
    expect(erp.postQuietly).not.toHaveBeenCalled();
  });
});
