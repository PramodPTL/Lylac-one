import { of } from 'rxjs';

import { ErpSalesComponent } from './erp-sales.component';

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
    const asked = ['productName', 'batchNo', 'quantity', 'mrp', 'discountPercent', 'gst', 'tax.total'];
    expect(screen.lineColumns.map(c => c.key).filter(k => asked.includes(k))).toEqual(asked);
  });
});
