import { of } from 'rxjs';

import { ErpSalesComponent } from './erp-sales.component';

describe('ErpSalesComponent', () => {
  const screenFor = (canSell: boolean) => {
    const erp = {
      can: (permission: string) => canSell || permission !== 'pos.sell',
      get: jasmine.createSpy('get').and.returnValue(of([])),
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
    expect(erp.get).toHaveBeenCalledWith('/sales/invoices');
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
});
