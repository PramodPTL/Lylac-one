import { Subject, of } from 'rxjs';

import { asTyped, ErpPurchasingComponent } from './erp-purchasing.component';

describe('ErpPurchasingComponent', () => {
  let units: { [path: string]: Subject<any> };
  let post: jasmine.Spy;
  let screen: ErpPurchasingComponent;
  let ask: jasmine.Spy;
  const strip = { unitCode: 'STRIP', factor: 10 };
  const box = { unitCode: 'BOX', factor: 100 };

  beforeEach(() => {
    units = {};
    ask = jasmine.createSpy('ask').and.returnValue(of(false));
    post = jasmine.createSpy('post').and.returnValue(new Subject());
    const products = [{ productId: 1, baseUnit: 'TABLET' }, { productId: 2, baseUnit: 'BOTTLE' }];
    const get = (path: string) => path.endsWith('/units') ? units[path] = new Subject()
      : of(path === '/catalog/products' ? products : []);
    const getPage = () => of({ items: [], total: 0 });
    screen = new ErpPurchasingComponent({ can: () => true, get, getQuietly: get, getPage, post } as any,
      { error: () => { }, success: () => { } } as any,
      { instant: (k: string) => k } as any, { ask } as any);
    screen.ngOnInit();
  });

  const reply = (id: number) => units[`/catalog/products/${id}/units`];

  it('buys by the strip unless another unit is chosen', () => {
    const line = screen.entry.lines[0];
    screen.chooseProduct(line, 1);
    reply(1).next([box, strip]);
    expect(line.unit).toBe('STRIP');
    expect(line.units.map(u => u.code)).toEqual(['TABLET', 'BOX', 'STRIP']);
    screen.saveDraft();
    const sent = JSON.parse(JSON.stringify(post.calls.mostRecent().args[1].lines[0]));
    expect(sent.unit).toBe('STRIP');
    expect('units' in sent || 'unitsFailed' in sent).toBeFalse();
  });

  it('buys a product without packs in its own unit', () => {
    const line = screen.entry.lines[0];
    screen.chooseProduct(line, 2);
    reply(2).next([]);
    expect(line.unit).toBe('BOTTLE');
    expect(screen.unitsKnown).toBeTrue();
  });

  it('cannot be saved when the packs cannot be read, until another try reads them', () => {
    const line = screen.entry.lines[0];
    screen.chooseProduct(line, 1);
    reply(1).error({ status: 500 });
    expect(line.unit).toBeNull();
    expect(line.unitsFailed).toBeTrue();
    expect(screen.unitsKnown).toBeFalse();

    screen.chooseProduct(line, 1);
    expect(line.unitsFailed).toBeFalse();
    expect(screen.unitsKnown).toBeFalse();
    reply(1).next([strip]);
    expect(line.unit).toBe('STRIP');
    expect(screen.unitsKnown).toBeTrue();
  });

  it('shows no failure of an earlier product', () => {
    const line = screen.entry.lines[0];
    screen.chooseProduct(line, 1);
    screen.chooseProduct(line, 2);
    reply(1).error({ status: 500 });
    expect(line.unitsFailed).toBeFalse();
    reply(2).next([]);
    expect(screen.unitsKnown).toBeTrue();
  });

  it('keeps the failure on screen when an earlier product fails after it', () => {
    const line = screen.entry.lines[0];
    screen.chooseProduct(line, 1);
    screen.chooseProduct(line, 2);
    reply(2).error({ status: 500 });
    reply(1).error({ status: 500 });
    expect(line.unitsFailed).toBeTrue();
  });

  it('waits for the unit before the bill can be saved, and ignores that of an earlier product', () => {
    const line = screen.entry.lines[0];
    expect(screen.unitsKnown).toBeTrue();
    screen.chooseProduct(line, 1);
    screen.chooseProduct(line, 2);
    reply(1).next([strip]);
    expect(screen.unitsKnown).toBeFalse();
    reply(2).next([]);
    expect(line.unit).toBe('BOTTLE');
    expect(screen.unitsKnown).toBeTrue();
  });

  describe('records added over the bill', () => {
    beforeEach(() => {
      Object.assign(screen.entry, { supplierId: 4, supplierInvoiceNo: 'A-1', roundOff: 0.4 });
      Object.assign(screen.entry.lines[0], { productId: 1, batchNo: 'B1', quantity: 5, rate: 20, typed: '' });
      screen.addLine();
      Object.assign(screen.entry.lines[1], { batchNo: 'N1', quantity: 7, rate: 11, typed: 'newmed' });
    });

    it('keep the bill, and choose the new product in the line that asked', () => {
      const before = JSON.stringify(screen.entry.lines[0]);
      screen.startProduct(screen.entry.lines[1], 'newmed');
      expect(screen.addingProduct.name).toBe('newmed');
      screen.productAdded({ productId: 9, name: 'Newmed', baseUnit: 'TABLET' }, true);
      expect(screen.addingProduct).toBeNull();
      expect(screen.entry.lines.length).toBe(2);
      expect(JSON.stringify(screen.entry.lines[0])).toBe(before);
      expect(screen.entry.lines[1])
        .toEqual(jasmine.objectContaining({ productId: 9, batchNo: 'N1', quantity: 7, rate: 11 }));
      expect(screen.productOf(9).name).toBe('Newmed');
      expect(screen.entry)
        .toEqual(jasmine.objectContaining({ supplierId: 4, supplierInvoiceNo: 'A-1', roundOff: 0.4 }));
    });

    it('from the button above, go to the first empty line, else to a new one', () => {
      screen.startProduct();
      expect(screen.addingProduct.name).toBe('newmed');
      screen.productAdded({ productId: 9, name: 'Newmed' });
      expect(screen.entry.lines[1].productId).toBe(9);
      screen.startProduct();
      expect(screen.addingProduct.name).toBe('');
      expect(screen.entry.lines.length).toBe(2);
      screen.productAdded({ productId: 10, name: 'Other' });
      expect(screen.entry.lines.map(l => l.productId)).toEqual([1, 9, 10]);
    });

    it('leave the bill as it was when they are cancelled', () => {
      const before = JSON.stringify(screen.entry);
      screen.startProduct(screen.entry.lines[1], 'newmed');
      screen.addingProduct = null;
      screen.startSupplier('Maha');
      screen.addingSupplier = null;
      expect(JSON.stringify(screen.entry)).toBe(before);
    });

    it('choose the new supplier and change nothing else', () => {
      const lines = JSON.stringify(screen.entry.lines);
      screen.startSupplier('Mahaveer');
      screen.supplierAdded({ id: 12, name: 'Mahaveer' }, true);
      expect(screen.entry.supplierId).toBe(12);
      expect(screen.supplierOf(12).name).toBe('Mahaveer');
      expect(JSON.stringify(screen.entry.lines)).toBe(lines);
    });
  });

  describe('batches in stock', () => {
    const batch = { batchNo: 'B1', expiryDate: '2028-01-31', mrp: 3.4 };
    let line: any;

    beforeEach(() => {
      line = screen.entry.lines[0];
      screen.chooseProduct(line, 1);
      reply(1).next([{ unitCode: 'STRIP', factor: 15 }]);
      line.rate = 20;
    });

    it('fill expiry and the MRP of the line\'s unit, and leave the rate', () => {
      line.known = batch;
      screen.pickBatch(line, batch);
      expect(line.expiryDate).toBe('2028-01-31');
      expect(line.mrp).toBe(51);
      expect(line.rate).toBe(20);
      expect(screen.mismatch(line)).toBeNull();
    });

    it('work the filled MRP out again when the unit changes, and keep a typed one', () => {
      line.units = [{ code: 'TABLET', factor: 1 }, { code: 'STRIP', factor: 15 }];
      screen.pickBatch(line, batch);
      expect(line.mrp).toBe(51);
      line.unit = 'TABLET';
      screen.unitChanged(line);
      expect(line.mrp).toBe(3.4);
      line.mrp = 4;
      line.unit = 'STRIP';
      screen.unitChanged(line);
      expect(line.mrp).toBe(4);
    });

    it('do not differ by the rounding of an MRP kept per tablet', () => {
      line.known = { ...batch, mrp: 2.2667 };
      line.expiryDate = '2028-01-31';
      line.mrp = 34;
      expect(screen.mismatch(line)).toBeNull();
      expect(screen.batchMrp(line)).toBe(34);
    });

    it('with another expiry or MRP are asked about before the bill is saved', () => {
      Object.assign(line, { known: batch, batchNo: 'B1', expiryDate: '2028-02-29', mrp: 60 });
      expect(screen.mismatch(line)).toEqual({ expiry: true, mrp: true });
      screen.checkAndSave();
      expect(ask).toHaveBeenCalledTimes(1);
      expect(post).not.toHaveBeenCalled();
      ask.and.returnValue(of(true));
      screen.checkAndSave();
      const sent = JSON.parse(JSON.stringify(post.calls.mostRecent().args[1].lines[0]));
      expect(Object.keys(sent)).not.toContain('known');
      expect(Object.keys(sent)).not.toContain('typed');
      expect(sent.mrp).toBe(60);
    });

    it('hold the bill while a typed number is looked up, again when the product changes', () => {
      expect(screen.batchesKnown).toBeTrue();
      line.batchNo = 'B1';
      line.known = null;
      screen.chooseProduct(line, 2);
      expect(screen.batchesKnown).toBeFalse();
      line.known = null;
      screen.chooseProduct(line, 2);
      expect(screen.batchesKnown).toBeTrue();
    });
  });

  describe('GST fix plan phase 4', () => {
    let postQuietly: jasmine.Spy;
    let entry: ErpPurchasingComponent;

    beforeEach(() => {
      postQuietly = jasmine.createSpy('postQuietly').and.returnValue(of({
        taxableTotal: 100, roundOff: 0, grandTotal: 112, printedTotal: 115, printedDifference: 3,
        lines: [{ tax: { rate: 12, cgst: 6, sgst: 6, igst: 0 }, productGstRate: 5, rateDiffers: true }],
      }));
      const get = (path: string) => of(path === '/catalog/products' ? [{ productId: 1, baseUnit: 'TABLET' }] : []);
      entry = new ErpPurchasingComponent({
        can: () => true, get, getQuietly: get, getPage: () => of({ items: [], total: 0 }), post, postQuietly,
      } as any, { error: () => { }, success: () => { } } as any,
        { instant: (k: string) => k } as any, { ask } as any);
      entry.ngOnInit();
      Object.assign(entry.entry, { supplierId: 4, supplierInvoiceNo: 'A-1', printedTotal: 115 });
      Object.assign(entry.entry.lines[0], { productId: 1, batchNo: 'B1', expiryDate: '2028-01-01', quantity: 10,
        rate: 10, mrp: 30, unit: 'TABLET', gstRate: null });
    });

    it('fills an empty GST % from the worked-out bill and adds up the tax heads', () => {
      entry.refreshPreview();
      expect(postQuietly).toHaveBeenCalledWith('/purchasing/invoices/preview',
        jasmine.objectContaining({ printedTotal: 115 }));
      expect(entry.entry.lines[0].gstRate).toBe(12);
      expect(entry.previewTax).toEqual({ cgst: 6, sgst: 6, igst: 0 });
      expect(entry.previewLine(entry.entry.lines[0]).rateDiffers).toBeTrue();
      expect(entry.totalOff).toBeTrue();
    });

    it('does not ask the server until the lines are complete', () => {
      entry.entry.lines[0].rate = null;
      entry.refreshPreview();
      expect(postQuietly).not.toHaveBeenCalled();
      expect(entry.preview).toBeNull();
    });

    it('blocks a bill\'s credit with the reason given', () => {
      entry.bill = { id: 7, itcStatus: 'PENDING' };
      entry.itcReason = 'Own use';
      entry.setItc(true);
      expect(post).toHaveBeenCalledWith('/purchasing/invoices/7/itc', { blocked: true, reason: 'Own use' });
    });
  });
});

describe('a bill line as it was typed (units plan, phase 3)', () => {
  const packs = [{ unitCode: 'STRIP', factor: 15 }];

  it('shows 10 STRIP at the strip rate and MRP, though stock is kept in tablets', () => {
    const line: any = asTyped({ quantity: 150, freeQuantity: 15, returnedQuantity: 20, rate: 6.6667, mrp: 2.2666,
      unitCost: 6.6667, boughtUnit: 'STRIP', boughtFactor: 15, boughtRate: 100, boughtMrp: 34, baseUnit: 'TABLET',
      packs });
    expect([line.boughtText, line.freeText, line.rateShown, line.mrpShown, line.unitCostText, line.returnedText])
      .toEqual(['10 STRIP', '1 STRIP', 100, 34, '6.6667 / TABLET', '1 STRIP + 5 TABLET (20)']);
  });

  it('shows a line saved before units were recorded in base units, as it was', () => {
    const line: any = asTyped({ quantity: 30, freeQuantity: 0, returnedQuantity: 0, rate: 2, mrp: 3, unitCost: 2,
      boughtUnit: null, boughtFactor: null, boughtRate: null, boughtMrp: null, baseUnit: 'TABLET', packs });
    expect([line.boughtText, line.freeText, line.rateShown, line.mrpShown, line.returnedText])
      .toEqual(['30 TABLET', '', 2, 3, '']);
  });
});
