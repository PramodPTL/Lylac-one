import { of, throwError } from 'rxjs';
import { ErpCatalogComponent } from './erp-catalog.component';

/** What a change of units asks and refreshes (ADR 0051). */
describe('ErpCatalogComponent', () => {
  let erp: any;
  let toastr: any;
  let screen: ErpCatalogComponent;

  beforeEach(() => {
    erp = jasmine.createSpyObj('erp', ['get', 'getPage', 'put', 'post', 'delete', 'can']);
    erp.get.and.returnValue(of([]));
    erp.getPage.and.returnValue(of({ items: [], total: 0 }));
    toastr = jasmine.createSpyObj('toastr', ['success', 'error']);
    screen = new ErpCatalogComponent(erp, toastr, { instant: (k: string) => k } as any);
    screen.selected = { productId: 7, baseUnit: 'STRIP' };
    screen.profile = { baseUnit: 'TABLET', looseSaleAllowed: false, reorderLevel: 0 };
  });

  it('renames the unit of stock only after the pharmacy confirms the count', () => {
    erp.put.and.returnValues(throwError(() => ({ error: { code: 'BASE_UNIT_HAS_STOCK' } })), of({ productId: 7, baseUnit: 'TABLET' }));
    spyOn(window, 'confirm').and.returnValue(true);
    screen.saveProfile();
    expect(erp.put.calls.allArgs().map(a => a[1].stockCountUnchanged)).toEqual([false, true]);
    expect(screen.selected.baseUnit).toBe('TABLET');
  });

  it('leaves the unit alone when the pharmacy says no', () => {
    erp.put.and.returnValue(throwError(() => ({ error: { code: 'BASE_UNIT_HAS_STOCK' } })));
    spyOn(window, 'confirm').and.returnValue(false);
    screen.saveProfile();
    expect(erp.put).toHaveBeenCalledTimes(1);
    expect(toastr.error).not.toHaveBeenCalled();
  });

  it('reads the product and its packs again after a pack is added, for what the shop sells', () => {
    erp.post.and.returnValue(of({}));
    const strip = { id: 3, unitCode: 'STRIP', factor: 10, sellable: true };
    erp.get.and.callFake((path: string) => of(path.endsWith('/units') ? [strip]
      : { productId: 7, baseUnit: 'TABLET', onlineFactor: 10 }));
    screen.setup = { baseUnit: 'TABLET', contentQuantity: null, contentUnit: '', looseSaleAllowed: false, packs: [] };
    screen.addPack({ unitCode: 'STRIP', holds: 10, of: 'TABLET', sellable: true });
    expect(erp.post.calls.mostRecent().args[1]).toEqual(jasmine.objectContaining({ unitCode: 'STRIP', factor: 10 }));
    expect(screen.selected.onlineFactor).toBe(10);
    expect(screen.setup.packs.map(p => p.unitCode)).toEqual(['STRIP']);
  });

  it('adds a box as the strips it holds, and shows saved packs that way', () => {
    erp.post.and.returnValue(of({}));
    const saved = [{ id: 4, unitCode: 'BOX', factor: 120, sellable: true },
      { id: 3, unitCode: 'STRIP', factor: 12, sellable: true }];
    erp.get.and.callFake((path: string) => of(path.endsWith('/units') ? saved : { productId: 7, baseUnit: 'TABLET' }));
    screen.setup = { baseUnit: 'TABLET', contentQuantity: null, contentUnit: '', looseSaleAllowed: false, packs: [] };
    screen.addPack({ unitCode: 'BOX', holds: 10, of: 'STRIP', sellable: true });
    expect(erp.post.calls.mostRecent().args[1].contains).toEqual({ unit: 'STRIP', quantity: 10 });
    expect(screen.setup.packs.map(p => [p.unitCode, p.holds, p.of]))
      .toEqual([['STRIP', 12, 'TABLET'], ['BOX', 10, 'STRIP']]);
  });

  it('saves the base unit, content and loose sale from the unit form, clearing an empty content', () => {
    erp.put.and.returnValue(of({ productId: 7, baseUnit: 'BOTTLE' }));
    screen.setup = { baseUnit: 'BOTTLE', contentQuantity: null, contentUnit: '', looseSaleAllowed: false, packs: [] };
    screen.saveProfile();
    expect(erp.put.calls.mostRecent().args[1]).toEqual(jasmine.objectContaining(
      { baseUnit: 'BOTTLE', contentQuantity: null, contentUnit: '', stockCountUnchanged: false }));
  });

  it('asks again before renaming a unit that stock was counted in, even with none in stock', () => {
    erp.put.and.returnValues(throwError(() => ({ error: { code: 'BASE_UNIT_HAS_HISTORY' } })),
      of({ productId: 7, baseUnit: 'TABLET' }));
    const asked = spyOn(window, 'confirm').and.returnValue(true);
    screen.saveProfile();
    expect(asked.calls.mostRecent().args[0]).toBe('ERP.CAT.BASE_UNIT_HISTORY');
    expect(erp.put.calls.allArgs().map(a => a[1].stockCountUnchanged)).toEqual([false, true]);
  });

  it('asks for the price of one strip when a new strip changes what the shop sells, then adds it with it', () => {
    const details = { oldUnit: 'TABLET', oldFactor: 1, newUnit: 'STRIP', newFactor: 12, shopPrice: 5 };
    const refused = { error: { code: 'ONLINE_UNIT_CHANGES', details } };
    erp.post.and.returnValues(throwError(() => refused), of({}));
    screen.setup = { baseUnit: 'TABLET', contentQuantity: null, contentUnit: '', looseSaleAllowed: false, packs: [] };
    screen.addPack({ unitCode: 'STRIP', holds: 12, of: 'TABLET', sellable: true });
    expect(toastr.error).not.toHaveBeenCalled();
    expect(screen.priceChange.newUnit).toBe('STRIP');
    screen.priceChange.shopPrice = 60;
    screen.savePriceChange();
    expect(erp.post.calls.mostRecent().args[1])
      .toEqual(jasmine.objectContaining({ unitCode: 'STRIP', shopPrice: 60 }));
    expect(screen.priceChange).toBeNull();
  });

  it('stops selling a pack with the new shop price when that changes the online unit', () => {
    const details = { oldUnit: 'STRIP', oldFactor: 12, newUnit: 'BOX', newFactor: 120, shopPrice: 60 };
    const refused = { error: { code: 'ONLINE_UNIT_CHANGES', details } };
    erp.put.and.returnValues(throwError(() => refused), of({}));
    screen.changePack({ id: 3, unitCode: 'STRIP', holds: 12, of: 'TABLET', sellable: false });
    screen.priceChange.shopPrice = 600;
    screen.savePriceChange();
    expect(erp.put.calls.allArgs().map(a => [a[0], a[1].shopPrice]))
      .toEqual([['/catalog/units/3', undefined], ['/catalog/units/3', 600]]);
  });

  it('removes a pack with the new shop price when the online unit changes', () => {
    const details = { oldUnit: 'STRIP', oldFactor: 12, newUnit: 'BOX', newFactor: 120, shopPrice: 60 };
    const refused = { error: { code: 'ONLINE_UNIT_CHANGES', details } };
    erp.delete.and.returnValues(throwError(() => refused), of({}));
    screen.deleteUnit({ id: 4 });
    screen.priceChange.shopPrice = 600;
    screen.savePriceChange();
    expect(erp.delete.calls.allArgs().map(a => a[0])).toEqual(['/catalog/units/4', '/catalog/units/4?shopPrice=600']);
  });

  it('shows any other refusal', () => {
    erp.post.and.returnValue(throwError(() => ({ error: { code: 'UNIT_CLASH', message: 'clash' } })));
    screen.setup = { baseUnit: 'TABLET', contentQuantity: null, contentUnit: '', looseSaleAllowed: false, packs: [] };
    screen.addPack({ unitCode: 'TABLET', holds: 10, of: 'TABLET', sellable: true });
    expect(toastr.error).toHaveBeenCalledWith('clash');
    expect(screen.priceChange).toBeNull();
  });
});
