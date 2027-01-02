import { FormBuilder } from '@angular/forms';
import { of, Subject, throwError } from 'rxjs';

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

  describe('loading a file', () => {
    let load: ErpMedicineLoadComponent;
    let done: number;
    const rows = (n: number) => Array.from({ length: n }, (_, i) => ['M' + i]);
    const calls = () => erp.postQuietly.calls.allArgs().map(([, body]: any) => [body.medicines.length, body.check]);
    const allAdded = (body: any) =>
      of(body.medicines.map((m: any, i: number) => ({ line: i + 1, name: m.name, outcome: 'ADDED' })));

    beforeEach(() => {
      localStorage.removeItem('lylac.import-columns');
      erp.postQuietly.and.callFake((path: string, body: any) => allAdded(body));
      load = new ErpMedicineLoadComponent(erp, translate);
      done = 0;
      load.loaded.subscribe(() => done++);
    });

    it('checks the file before it saves anything, and then sends only what can be added', () => {
      const line = (n: number, outcome: string, message: string = null) =>
        ({ line: n, name: 'M' + n, outcome, message });
      erp.postQuietly.and.returnValue(of([line(1, 'ADDED'), line(2, 'SKIPPED'), line(3, 'REFUSED', 'HSN')]));
      load.open([['Medicine'], ['M1'], ['M2'], ['M3']]);
      expect(load.matched).toBeTrue();
      load.check();
      expect([load.checked.added.length, load.checked.skipped, load.incomplete]).toEqual([1, 1, 1]);
      expect(load.checked.refused).toEqual([{ row: 4, name: 'M3', message: 'HSN' }]);
      expect(done).toBe(0);

      erp.postQuietly.and.returnValue(of([line(1, 'ADDED')]));
      load.save();
      expect(calls()).toEqual([[3, true], [1, false]]);
      expect(done).toBe(1);
    });

    it('sends a long file in parts', () => {
      load.open([['name'], ...rows(4500)]);
      load.check();
      load.save();
      expect(calls()).toEqual([[2000, true], [2000, true], [500, true], [2000, false], [2000, false], [500, false]]);
      expect(load.checked.added.length).toBe(4500);
      expect(done).toBe(1);
    });

    it('carries on from the part that failed', () => {
      load.open([['name'], ...rows(4500)]);
      load.check();
      let n = 0;
      erp.postQuietly.calls.reset();
      erp.postQuietly.and.callFake((path: string, body: any) =>
        ++n === 2 ? throwError(() => ({ status: 0 })) : allAdded(body));
      load.save();
      expect(load.failure).toBe('ERP.FAILED');
      expect([load.pass.done, load.busy, done]).toEqual([2000, false, 0]);

      load.go();
      expect(calls()).toEqual([[2000, false], [2000, false], [2000, false], [500, false]]);
      expect([load.failure, done]).toEqual(['', 1]);
    });

    it('stops when asked, and has the list read again if some were added', () => {
      const answers: Subject<any>[] = [];
      load.open([['name'], ...rows(4500)]);
      load.check();
      erp.postQuietly.and.callFake(() => {
        answers.push(new Subject());
        return answers[answers.length - 1];
      });
      load.save();
      answers[0].next(rows(2000).map(([name], i) => ({ line: i + 1, name, outcome: 'ADDED' })));
      load.stop();
      expect(answers[1].observed).toBeFalse();
      expect([load.pass.done, load.busy]).toEqual([2000, false]);
      load.close();
      expect(done).toBe(1);
    });

    it('needs a new check after a column or a default is changed', () => {
      load.open([['name', 'other'], ['A', 'B']]);
      load.check();
      expect(load.isChecked).toBeTrue();
      load.changed();
      expect(load.isChecked).toBeFalse();
    });

    it('does not check a file without a name column or without medicines', () => {
      load.open([['a', 'b'], ['1', '2']]);
      expect(load.matched).toBeFalse();
      load.open([['name']]);
      expect(load.failure).toBe('ERP.MED.NO_LINES');
      expect(erp.postQuietly).not.toHaveBeenCalled();
    });
  });
});
