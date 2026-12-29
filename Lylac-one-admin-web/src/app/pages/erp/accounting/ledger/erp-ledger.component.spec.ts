import { of, Subject, throwError } from 'rxjs';

import { ErpLedgerComponent } from './erp-ledger.component';

describe('ErpLedgerComponent', () => {
  const answer = (accountId: number, more: any = {}) => ({
    accountId, code: '1000', name: 'Cash', from: '2026-12-01', to: '2026-12-30', opening: 100,
    rows: [{ debit: 0.1, credit: 0, balance: 100.1 }, { debit: 0.2, credit: 150, balance: -49.7 }],
    closing: -49.7, ...more,
  });
  let get: jasmine.Spy;
  let screen: ErpLedgerComponent;

  const open = (account: number) => {
    screen.account = account;
    screen.ngOnChanges();
  };

  beforeEach(() => {
    get = jasmine.createSpy('get').and.callFake((path: string) => of(answer(+path.split('/').pop())));
    screen = new ErpLedgerComponent({ getQuietly: get } as any, { instant: (k: string) => k } as any);
    screen.accounts = [{ id: 1, type: 'ASSET' }, { id: 2, type: 'LIABILITY' }];
  });

  it('takes the period from the first answer and shows the figures of the API as they are', () => {
    open(1);
    expect(get).toHaveBeenCalledOnceWith('/accounting/ledger/1', {});
    expect([screen.from, screen.to]).toEqual(['2026-12-01', '2026-12-30']);
    expect([screen.debit, screen.credit]).toEqual([0.3, 150]);
    expect([screen.ledger.opening, screen.ledger.closing]).toEqual([100, -49.7]);
  });

  it('says on which side a balance stands, from the type of the account', () => {
    open(1);
    expect([screen.side(5), screen.side(-5), screen.side(0)]).toEqual(['Dr', 'Cr', '']);
    expect(screen.size(-5)).toBe(5);
    screen.choose(2);
    expect([screen.side(5), screen.side(-5)]).toEqual(['Cr', 'Dr']);
  });

  it('asks for the chosen dates, but not for a period that ends before it starts', () => {
    open(1);
    screen.from = '2026-11-01';
    screen.load();
    expect(get.calls.mostRecent().args[1]).toEqual({ from: '2026-11-01', to: '2026-12-30' });
    screen.from = '2027-01-01';
    screen.load();
    expect(screen.backwards).toBeTrue();
    expect(get).toHaveBeenCalledTimes(2);
  });

  it('ignores the slow answer of an account that is no longer chosen', () => {
    const slow = new Subject<any>();
    get.and.returnValues(slow, of(answer(2)));
    open(1);
    screen.choose(2);
    slow.next(answer(1));
    expect(screen.ledger.accountId).toBe(2);
  });

  it('says when the ledger was cut off, and when it could not be read', () => {
    get.and.returnValue(of(answer(1, { rows: Array(2000).fill({ debit: 1, credit: 0, balance: 1 }) })));
    open(1);
    expect(screen.cut).toBeTrue();
    get.and.returnValue(throwError(() => ({ status: 500 })));
    screen.load();
    expect([screen.failed, screen.ledger, screen.loading]).toEqual([true, null, false]);
  });

  it('names the vouchers it knows and leaves another as it is', () => {
    expect(screen.voucher('SALES_INVOICE')).toBe('ERP.ACC.VOUCHER.SALES_INVOICE');
    expect(screen.voucher('SOMETHING_NEW')).toBe('SOMETHING_NEW');
  });
});
