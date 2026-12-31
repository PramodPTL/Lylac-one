import { of } from 'rxjs';

import { asSold, ErpSalesComponent } from './erp-sales.component';

describe('ErpSalesComponent', () => {
  const screenFor = (canSell: boolean) => {
    const erp = {
      can: (permission: string) => canSell || permission !== 'pos.sell',
      get: jasmine.createSpy('get').and.returnValue(of([])),
      getPage: jasmine.createSpy('getPage').and.returnValue(of({ items: [], total: 0 })),
      post: jasmine.createSpy('post').and.returnValue(of({})),
    };
    const toastr = { success: () => { } };
    const screen = new ErpSalesComponent(erp as any, toastr as any, { instant: (k: string) => k } as any);
    screen.ngOnInit();
    return { erp, screen };
  };

  it('opens on the counter for a cashier, and on the invoices for staff who cannot sell', () => {
    expect(screenFor(true).screen.tab).toBe('counter');
    const { erp, screen } = screenFor(false);
    expect(screen.tab).toBe('invoices');
    expect(erp.getPage).toHaveBeenCalledWith('/sales/invoices', jasmine.objectContaining({ page: '0' }));
  });

  it('pays a cash refund from the session the counter has open', () => {
    const { erp, screen } = screenFor(true);
    screen.session = { id: 7 };
    screen.invoice = { id: 31 };
    screen.returning[4] = 2;
    screen.returnReason = 'Damaged';
    screen.takeBack();
    expect(erp.post).toHaveBeenCalledWith('/sales/returns', { invoiceId: 31, reason: 'Damaged', refundMethod: 'CASH',
      sessionId: 7, lines: [{ invoiceLineId: 4, quantity: 2 }] });
  });

  it('shows the lines of an invoice in the order of the counter, with their GST', () => {
    const { erp, screen } = screenFor(true);
    erp.get.and.returnValue(of({ id: 31, lines: [{ id: 4, tax: { taxableValue: 100, total: 112 } }, { id: 5 }] }));
    screen.openInvoice({ action: 'open', row: { id: 31 } });
    expect(screen.invoice.lines.map(l => l.gst)).toEqual([12, null]);
    // quantity and MRP as bought (units plan, phase 4)
    const asked = ['productName', 'batchNo', 'quantityText', 'mrpText', 'discountPercent', 'gst', 'tax.total'];
    expect(screen.lineColumns.map(c => c.key).filter(k => asked.includes(k))).toEqual(asked);
  });
});

describe('an invoice line as the customer bought it (units plan, phase 4)', () => {
  it('shows 2 STRIP at the strip MRP, and counts the return in strips and tablets', () => {
    const line: any = asSold({ quantity: 24, returnedQuantity: 5, mrp: 10, unitPrice: 10, baseUnit: 'TABLET',
      soldUnit: 'STRIP', soldFactor: 12, quantityText: '2 STRIP', unitMrp: 120, mrpUnit: 'STRIP' });
    expect([line.quantityText, line.mrpText, line.priceText, line.returnedText, line.leftText])
      .toEqual(['2 STRIP', '120 / STRIP', '10 / TABLET', '5 TABLET', '1 STRIP + 7 TABLET (19)']);
    expect(line.unitPacks).toEqual([{ unitCode: 'STRIP', factor: 12 }]);
  });

  it('shows the part of a strip from one batch in tablets, and an old line as a number', () => {
    const part: any = asSold({ quantity: 5, returnedQuantity: 0, mrp: 10, unitPrice: 6.6666, baseUnit: 'TABLET',
      soldUnit: 'TABLET', soldFactor: 1, quantityText: '5 TABLET', unitMrp: 10, mrpUnit: 'TABLET' });
    expect([part.quantityText, part.priceText, part.unitPacks]).toEqual(['5 TABLET', '6.6666 / TABLET', []]);
    const old: any = asSold({ quantity: 3, returnedQuantity: 0, mrp: 4, unitPrice: 4 });
    expect([old.quantityText, old.mrpText, old.leftText]).toEqual(['3', '4', '3']);
  });
});
