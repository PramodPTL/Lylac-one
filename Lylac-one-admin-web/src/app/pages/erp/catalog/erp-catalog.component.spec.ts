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

  it('reads the product again after a pack is added, for what the shop sells', () => {
    erp.post.and.returnValue(of({}));
    erp.get.and.callFake((path: string) => of(path.endsWith('/units') ? [{ unitCode: 'STRIP' }] : { productId: 7, onlineFactor: 10 }));
    screen.addUnit();
    expect(screen.selected.onlineFactor).toBe(10);
    expect(screen.units.length).toBe(1);
  });
});
