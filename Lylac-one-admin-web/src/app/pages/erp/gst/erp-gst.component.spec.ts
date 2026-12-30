import { of } from 'rxjs';

import { ErpGstComponent } from './erp-gst.component';

/** GST fix plan phase 8: the GST section's figures open their bills, and its due dates and problems. */
describe('ErpGstComponent', () => {
  const amounts = (tax: number) => ({ taxable: 100, cgst: tax / 2, sgst: tax / 2, igst: 0, cess: 0 });
  const report = {
    registrationId: 1, gstin: '08ABCDE1234F1Z5', scheme: 'REGULAR', from: '2026-11-01', to: '2026-11-30',
    periodKind: 'MONTH', booksMatch: false, unassignedDocuments: 2,
    b2b: [{ kind: 'SALE', documentId: 7, number: 'JP1/SI26/000001', amounts: amounts(12) }],
    b2cl: [], b2cs: [], creditNotesRegistered: [], creditNotesUnregistered: [], hsn: [], nilTable: [],
    documentsIssued: [],
    inward: [{ kind: 'PURCHASE', documentId: 9, status: 'MATCHED', amounts: amounts(12) },
      { kind: 'PURCHASE', documentId: 10, status: 'PENDING', amounts: amounts(6) }],
    debitNotes: [], expenses: [], supplierCredits: [], itcReversals: [],
    outward: amounts(12), inputTax: amounts(18), itcUsable: amounts(12), netPayable: amounts(0),
  };
  let screen: ErpGstComponent;

  beforeEach(() => {
    const erp = { can: () => true, get: () => of(null) };
    screen = new ErpGstComponent(erp as any, { success: () => {}, error: () => {} } as any,
      { instant: (k: string) => k } as any);
    screen.returns = report;
  });

  it('opens the bills behind the usable credit, each linking to its bill', () => {
    screen.openDrill('usable');
    expect(screen.drill.rows.length).toBe(1);
    expect(screen.documentLink(screen.drill.rows[0])).toEqual({ path: '/pages/erp/purchasing', params: { bill: 9 } });
    screen.openDrill('output');
    expect(screen.documentLink(screen.drill.rows[0])).toEqual({ path: '/pages/erp/sales', params: { invoice: 7 } });
    screen.openDrill('pending');
    expect(screen.drill.rows.map(r => r.documentId)).toEqual([10]);
  });

  it('lists what needs fixing', () => {
    const keys = screen.problems.map(p => p.key);
    expect(keys).toContain('ERP.GSTR.P_BOOKS');
    expect(keys).toContain('ERP.GSTR.UNASSIGNED');
    expect(keys).toContain('ERP.GSTR.P_PENDING');
  });

  it('gives the month\'s usual due dates', () => {
    expect(screen.dueDates).toEqual([{ key: 'ERP.GSTR.DUE_GSTR1', params: { date: '2026-12-11' } },
      { key: 'ERP.GSTR.DUE_GSTR3B', params: { date: '2026-12-20' } }]);
  });
});
