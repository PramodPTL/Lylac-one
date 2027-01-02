import { fakeAsync, tick } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { Medicine } from '../../shared/medicine';
import { ErpAddFromListComponent } from './erp-add-from-list.component';

describe('ErpAddFromListComponent', () => {
  const dolo: Medicine = { id: 7, name: 'Dolo 650', baseUnit: 'TABLET', complete: true,
    packs: [{ unitCode: 'STRIP', factor: 15, sellable: true }] } as Medicine;
  const syrup: Medicine = { id: 8, name: 'Syrup', baseUnit: 'BOTTLE', complete: true, packs: [] } as Medicine;
  let erp: any;
  let screen: ErpAddFromListComponent;

  beforeEach(() => {
    erp = {
      getQuietly: jasmine.createSpy().and.returnValue(of([dolo, syrup])),
      postQuietly: jasmine.createSpy().and.returnValue(of([{ productId: 1 }])),
    };
    screen = new ErpAddFromListComponent(erp, { instant: (k: string) => k } as any);
    screen.ngOnInit();
  });

  afterEach(() => screen.ngOnDestroy());

  it('shows the list at once, then what the search finds', fakeAsync(() => {
    expect(screen.found.length).toBe(2);
    screen.query = ' dolo ';
    screen.look();
    tick(300);
    expect(erp.getQuietly.calls.mostRecent().args).toEqual(['/catalog/global', { q: 'dolo' }]);
  }));

  it('searches again after a failed search', fakeAsync(() => {
    erp.getQuietly.and.returnValue(throwError(() => ({ status: 500 })));
    screen.look();
    tick(300);
    expect(screen.searchFailed).toBeTrue();
    erp.getQuietly.and.returnValue(of([dolo]));
    screen.look();
    tick(300);
    expect(screen.searchFailed).toBeFalse();
    expect(screen.found).toEqual([dolo]);
  }));

  it('offers only medicines that are complete and not in the store yet', () => {
    expect(screen.can(dolo)).toBeTrue();
    expect(screen.can({ ...dolo, complete: false })).toBeFalse();
    expect(screen.can({ ...dolo, productId: 3 })).toBeFalse();
  });

  it('adds only when every ticked medicine has a price in rupees and paise', () => {
    expect(screen.ready).toBeFalse();
    screen.tick(dolo, true);
    screen.tick(syrup, true);
    screen.chosen[0].price = 31.5;
    expect(screen.ready).toBeFalse();
    screen.chosen[1].price = 1.005;
    expect(screen.ready).toBeFalse();
    screen.chosen[1].price = 80;
    expect(screen.ready).toBeTrue();
    screen.tick(syrup, false);
    const added = jasmine.createSpy();
    screen.added.subscribe(added);
    screen.add();
    expect(erp.postQuietly).toHaveBeenCalledOnceWith('/catalog/products/from-list',
      { medicines: [{ globalProductId: 7, shopPrice: 31.5 }] });
    expect(added).toHaveBeenCalledWith([{ productId: 1 }]);
  });

  it('keeps what was chosen and shows the reason when nothing was added', () => {
    erp.postQuietly.and.returnValue(throwError(() => ({ error: { message: 'Dolo 650: this branch already has it' } })));
    screen.tick(dolo, true);
    screen.chosen[0].price = 30;
    screen.add();
    expect(screen.failure).toContain('Dolo 650');
    expect(screen.chosen.length).toBe(1);
    expect(screen.saving).toBeFalse();
  });
});
