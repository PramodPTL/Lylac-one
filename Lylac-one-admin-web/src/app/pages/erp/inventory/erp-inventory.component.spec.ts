import { convertToParamMap } from '@angular/router';
import { BehaviorSubject, of } from 'rxjs';

import { ErpInventoryComponent } from './erp-inventory.component';

describe('ErpInventoryComponent', () => {
  const batch = { id: 7, batchNo: 'B1', productName: 'Dolo 650', status: 'ACTIVE', onHand: 10, reserved: 0 };
  let address: BehaviorSubject<any>;
  let router: any;
  let erp: any;
  let answer: boolean;
  let screen: ErpInventoryComponent;

  const open = (permissions: string[], params: Record<string, string> = {}) => {
    address = new BehaviorSubject(convertToParamMap(params));
    router = { navigate: jasmine.createSpy('navigate') };
    answer = true;
    erp = {
      context$: { value: { erpInventoryActive: true } },
      can: (p: string) => permissions.includes(p),
      getPage: jasmine.createSpy('getPage').and.returnValue(of({ items: [], total: 0 })),
      getQuietly: jasmine.createSpy('getQuietly').and.returnValue(of([])),
      put: jasmine.createSpy('put').and.returnValue(of({})),
    };
    const translate = { instant: (k: string) => k, currentLang: 'en' } as any;
    screen = new ErpInventoryComponent(erp, { success: () => { }, error: () => { } } as any, translate, router,
      { queryParamMap: address } as any, { ask: () => of(answer) } as any);
    screen.ngOnInit();
  };
  const offered = (row: any) => screen.batchActions.filter(a => a.when(row)).map(a => a.id);
  const lastAsked = () => erp.getPage.calls.mostRecent().args;

  afterEach(() => screen.ngOnDestroy());

  it('opens the adjustment over the list, and reads the list again once it is saved', () => {
    open(['inventory.adjust'], { tab: 'batches' });
    screen.onBatchAction({ action: 'adjust', row: batch });
    expect(screen.adjusting).toBe(batch);
    const before = erp.getPage.calls.count();
    screen.adjusted(7);
    expect(screen.adjusting).toBeNull();
    expect(erp.getPage.calls.count()).toBe(before + 1);
    expect(lastAsked()[0]).toBe('/inventory/batches');
  });

  it('offers each action only to staff who may do it', () => {
    open(['inventory.adjust']);
    expect(offered(batch)).toEqual(['adjust']);
    open(['inventory.adjust', 'inventory.approve']);
    expect(offered(batch)).toEqual(['adjust', 'quarantine']);
    expect(offered({ ...batch, status: 'QUARANTINED' })).toEqual(['adjust', 'release']);
    open([]);
    expect(offered(batch)).toEqual([]);
  });

  it('sends a batch\'s units to another branch, and receives only what this branch is to receive', () => {
    open(['inventory.adjust']);
    erp.context$.value = { erpInventoryActive: true, branchId: 1, branches: [{ id: 1, name: 'Jaipur', active: true },
      { id: 2, name: 'Ahmedabad', active: true }] };
    erp.post = jasmine.createSpy('post').and.returnValue(of({ kind: 'TAX_INVOICE', number: 'MN1/ST26/000001' }));
    expect(offered(batch)).toContain('transfer');
    screen.onBatchAction({ action: 'transfer', row: batch });
    expect(screen.transfer.toBranchId).toBe(2);
    screen.transfer.quantity = 4;
    screen.sendTransfer();
    expect(erp.post).toHaveBeenCalledWith('/inventory/transfers',
      { toBranchId: 2, note: '', lines: [{ batchId: 7, quantity: 4 }] });
    expect(screen.sending).toBeNull();
    const receive = screen.transferActions[0];
    expect(receive.when({ status: 'SENT', toBranchId: 1 })).toBeTrue();
    expect(receive.when({ status: 'SENT', toBranchId: 2 })).toBeFalse();
    expect(receive.when({ status: 'RECEIVED', toBranchId: 1 })).toBeFalse();
  });

  it('asks why before setting a batch aside, and asks before putting it back on sale', () => {
    open(['inventory.approve']);
    screen.onBatchAction({ action: 'quarantine', row: batch });
    expect(screen.quarantining).toBe(batch);
    expect(erp.put).not.toHaveBeenCalled();
    answer = false;
    screen.onBatchAction({ action: 'release', row: batch });
    expect(erp.put).not.toHaveBeenCalled();
    answer = true;
    screen.onBatchAction({ action: 'release', row: batch });
    expect(erp.put).toHaveBeenCalledOnceWith('/inventory/batches/7/status/ACTIVE', {});
  });

  it('takes the tab and the place in the expiry list from the address', () => {
    open(['inventory.view'], { tab: 'expiry', status: '30', page: '2' });
    expect(screen.tab).toBe('expiry');
    expect(lastAsked()).toEqual(['/inventory/expiry/batches',
      { status: '30', page: '1', count: '25', sort: 'expiry', direction: 'asc' }]);
    address.next(convertToParamMap({ tab: 'expiry' }));
    expect(lastAsked()[1].page).toBe('0');
    screen.show('batches');
    expect(router.navigate.calls.mostRecent().args[1].queryParams).toEqual({ tab: 'batches' });
    address.next(convertToParamMap({}));
    expect(screen.tab).toBe('stock');
    expect(lastAsked()[0]).toBe('/inventory/stock');
  });

  it('receives stock in the usual pack, with the prices of one pack, and says how many base units come in', () => {
    open(['inventory.adjust']);
    screen.pickReceiptProduct({ productId: 9, baseUnit: 'TABLET', packs: [{ unitCode: 'BOX', factor: 120 },
      { unitCode: 'STRIP', factor: 12 }] });
    expect(screen.receiptUnits.map(u => u.code)).toEqual(['TABLET', 'BOX', 'STRIP']);
    expect(screen.receipt.unit).toBe('STRIP');
    expect(screen.receiptFactor).toBe(12);
    screen.pickReceiptProduct({ productId: 10, baseUnit: 'BOTTLE', packs: [] });
    expect(screen.receipt.unit).toBe('BOTTLE');
    expect(screen.receiptFactor).toBe(1);
  });
  it('shows every quantity with its unit, and batch prices per strip on request (units plan, phase 3)', () => {
    open([], { tab: 'batches' });
    const strip = { ...batch, onHand: 103, reserved: 12, available: 91, mrp: 2.5, sellingPrice: 2, purchaseCost: 1.5,
      baseUnit: 'TABLET', packs: [{ unitCode: 'STRIP', factor: 10 }] };
    erp.getPage.and.returnValue(of({ items: [strip], total: 1 }));
    screen.load();
    const row: any = screen.batchList.rows[0];
    expect([row.onHandUnits, row.reservedUnits, row.availableUnits])
      .toEqual(['10 STRIP + 3 TABLET (103)', '1 STRIP + 2 TABLET (12)', '9 STRIP + 1 TABLET (91)']);
    expect([row.priceUnit, row.mrpShown]).toEqual(['TABLET', 2.5]);
    screen.toggleBatchPrices();
    const perStrip: any = screen.batchList.rows[0];
    expect([perStrip.priceUnit, perStrip.mrpShown, perStrip.sellingPriceShown, perStrip.purchaseCostShown])
      .toEqual(['STRIP', 25, 20, 15]);
    expect(screen.batchColumns.map(c => c.key)).not.toContain('onHand');
  });

  it('shows stock, movements and holds with their unit', () => {
    const units = { baseUnit: 'TABLET', packs: [{ unitCode: 'STRIP', factor: 10 }] };
    open([]);
    const stock = { ...units, onHand: 25, reserved: 0, quarantined: 0, available: 25, reorderLevel: 20 };
    erp.getPage.and.returnValue(of({ items: [stock], total: 1 }));
    screen.load();
    expect((screen.stockList.rows[0] as any).reorderLevelUnits).toBe('2 STRIP (20)');
    erp.getPage.and.returnValue(of({ items: [{ ...units, onHandChange: -5, onHandAfter: 20 }], total: 1 }));
    screen.movementList.load();
    expect((screen.movementList.rows[0] as any).onHandChangeUnits).toBe('-5 TABLET');
    erp.getPage.and.returnValue(of({ items: [{ ...units, quantity: 10 }], total: 1 }));
    screen.reservationList.load();
    expect((screen.reservationList.rows[0] as any).quantityUnits).toBe('1 STRIP (10)');
  });
});
