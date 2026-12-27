import { SimpleChange } from '@angular/core';
import { fakeAsync, tick } from '@angular/core/testing';
import { Subject, of, throwError } from 'rxjs';

import { ErpCounterComponent } from './erp-counter.component';

describe('ErpCounterComponent', () => {
  let answers: { path: string; body: any; reply: Subject<any> }[];
  let toastr: any;
  let screen: ErpCounterComponent;
  const session = { id: 7, number: 'MAIN/POS/1', expectedCash: 750.1 };
  const sent = (path: string) => answers.filter(a => a.path.endsWith(path));

  beforeEach(() => {
    answers = [];
    toastr = { success: jasmine.createSpy('success'), error: jasmine.createSpy('error') };
    const erp = {
      can: () => true,
      get: (path: string) => of(path === '/sales/pos/session' ? { open: true, session } : []),
      post: (path: string, body: any) => {
        const reply = new Subject<any>();
        answers.push({ path, body, reply });
        return reply;
      },
    };
    screen = new ErpCounterComponent(erp as any, toastr, { instant: (k: string) => k } as any);
    screen.ngOnInit();
  });

  const billOf = (total: number) => {
    screen.add({ productId: 1, name: 'Dolo 650', available: 33 });
    sent('/quote').pop().reply.next({ grandTotal: total, lines: [] });
  };

  it('sends a sale once however often it is pressed', () => {
    billOf(50);
    screen.sell();
    screen.sell();
    expect(sent('/pos/sales').length).toBe(1);
    expect(screen.canComplete).toBeFalse();
  });

  it('retries a failed sale with the same key and keeps the bill, then takes a new key', () => {
    billOf(50);
    screen.sell();
    sent('/pos/sales')[0].reply.error({ status: 0 });
    expect(screen.cart.length).toBe(1);
    screen.sell();
    const [first, retry] = sent('/pos/sales');
    expect(retry.body.idempotencyKey).toBe(first.body.idempotencyKey);

    retry.reply.next({ id: 1, number: 'SI/1' });
    expect(screen.cart.length).toBe(0);
    billOf(20);
    screen.sell();
    expect(sent('/pos/sales')[2].body.idempotencyKey).not.toBe(first.body.idempotencyKey);
  });

  it('takes a new key only after the cashier is told the first try was saved', () => {
    billOf(50);
    const key = screen.saleKey;
    screen.sell();
    sent('/pos/sales')[0].reply.error({ error: { code: 'SALE_KEY_REUSED', message: 'Already saved as SI/1' } });
    expect(toastr.error).toHaveBeenCalledWith('Already saved as SI/1');
    expect(screen.saleKey).not.toBe(key);
  });

  it('ignores a price that answers for an earlier version of the bill', () => {
    screen.add({ productId: 1, name: 'Dolo 650', available: 33 });
    screen.cart[0].quantity = 2;
    screen.reprice();
    const [old, latest] = sent('/quote');
    latest.reply.next({ grandTotal: 100, lines: [] });
    old.reply.next({ grandTotal: 50, lines: [] });
    expect(screen.quote.grandTotal).toBe(100);
    expect(screen.payments[0].amount).toBe(100);
  });

  it('cannot complete a sale while the new price is on its way', () => {
    billOf(50);
    screen.cart[0].quantity = 2;
    screen.reprice();
    expect(screen.canComplete).toBeFalse();
  });

  it('shows no total when the changed bill cannot be priced', () => {
    billOf(50);
    screen.cart[0].quantity = 99;
    screen.reprice();
    sent('/quote').pop().reply.error({ error: { message: 'Not enough stock' } });
    expect(screen.quote).toBeNull();
    expect(screen.canComplete).toBeFalse();
  });

  it('adds split payments to the paisa', () => {
    billOf(0.3);
    screen.payments = [{ method: 'CASH', amount: 0.1 }, { method: 'UPI', amount: 0.2 }];
    expect(screen.canComplete).toBeTrue();
  });

  it('closes the counter only with the cash counted, and shows the difference', () => {
    screen.startClosing();
    expect(screen.closingCounter).toBeTrue();
    screen.closeSession();
    expect(sent('/close').length).toBe(0);

    screen.countedCash = 700;
    expect(screen.cashDifference).toBe(-50.1);
    screen.closeSession();
    screen.closeSession();
    expect(sent('/close').length).toBe(1);
    expect(sent('/close')[0].body).toEqual({ countedCash: 700 });
    sent('/close')[0].reply.next({ countedCash: 700 });
    expect(screen.session).toBeNull();
  });

  it('counts an empty drawer as 0, not as missing', () => {
    screen.startClosing();
    screen.countedCash = 0;
    expect(screen.cashCounted).toBeTrue();
  });

  it('keeps the counter open when closing fails', () => {
    screen.startClosing();
    screen.countedCash = 700;
    screen.closeSession();
    sent('/close')[0].reply.error({ error: { message: 'down' } });
    expect(screen.session).not.toBeNull();
    expect(screen.closing).toBeFalse();
  });

  it('tells the sales screen which session is open, and when it closes', () => {
    const sessions = [];
    screen.sessionChange.subscribe(s => sessions.push(s));
    screen.startClosing();
    screen.countedCash = 750.1;
    screen.closeSession();
    sent('/close')[0].reply.next({ countedCash: 750.1 });
    expect(sessions).toEqual([session, null]);
  });

  it('reads the session again when its tab is shown again, and keeps the bill', () => {
    billOf(50);
    const get = spyOn(screen.erp as any, 'get').and.callThrough();
    const shown = (active: boolean) => {
      screen.active = active;
      screen.ngOnChanges({ active: new SimpleChange(!active, active, false) });
    };
    shown(false);
    expect(get).not.toHaveBeenCalled();
    shown(true);
    expect(get).toHaveBeenCalledOnceWith('/sales/pos/session');
    expect(screen.cart.length).toBe(1);
  });

  it('says so when the session cannot be read before closing', () => {
    (screen.erp as any).get = () => throwError(() => ({ error: { message: 'down' } }));
    screen.startClosing();
    expect(screen.closingCounter).toBeFalse();
    expect(toastr.error).toHaveBeenCalledWith('down');
  });

  it('goes to the search with F2 and after a sale, but not while another tab is shown', fakeAsync(() => {
    const search = jasmine.createSpyObj('search', ['focus', 'clear']);
    screen.medicineSearch = search;
    screen.active = false;
    screen.toSearch();
    expect(search.focus).not.toHaveBeenCalled();

    screen.active = true;
    const f2 = new KeyboardEvent('keydown', { key: 'F2', cancelable: true });
    screen.toSearch(f2);
    expect(search.focus).toHaveBeenCalledTimes(1);
    expect(f2.defaultPrevented).toBeTrue();

    billOf(50);
    screen.sell();
    sent('/pos/sales')[0].reply.next({ id: 1, number: 'SI/1' });
    tick();
    expect(search.clear).toHaveBeenCalled();
    expect(search.focus).toHaveBeenCalledTimes(2);
  }));

  it('goes to the quantity of the chosen medicine, also when it is on the bill already', fakeAsync(() => {
    const inputs = [0, 1].map(() => jasmine.createSpyObj('input', ['focus', 'select']));
    screen.quantities = { get: (i: number) => ({ nativeElement: inputs[i] }) } as any;
    screen.addAndCount({ productId: 1, name: 'Dolo 650', available: 33 });
    screen.addAndCount({ productId: 2, name: 'Azithral', available: 5 });
    tick();
    screen.addAndCount({ productId: 1, name: 'Dolo 650', available: 33 });
    tick();
    expect(screen.cart.map(l => l.quantity)).toEqual([2, 1]);
    expect(inputs[0].focus).toHaveBeenCalledTimes(2);
    expect(inputs[1].select).toHaveBeenCalledTimes(1);
  }));

  it('prices and sells a line from the chosen batch, and from the first to expire when none is chosen', () => {
    billOf(50);
    expect(sent('/quote').pop().body.lines[0].batchId).toBeNull();

    screen.choosingBatch = screen.cart[0];
    screen.chooseBatch(0, { id: 12, batchNo: 'D21', available: 20 });
    expect(screen.choosingBatch).toBeNull();
    expect(screen.canComplete).toBeFalse();
    const priced = sent('/quote').pop();
    expect(priced.body.lines[0].batchId).toBe(12);
    priced.reply.next({ grandTotal: 55, lines: [] });
    screen.sell();
    expect(sent('/pos/sales')[0].body.lines[0].batchId).toBe(12);
    sent('/pos/sales')[0].reply.error({ status: 0 });

    screen.chooseBatch(0, null);
    expect(sent('/quote').pop().body.lines[0].batchId).toBeNull();
  });

  it('prices and sells to the chosen customer, then starts the next bill as a walk-in', () => {
    billOf(50);
    expect(sent('/quote').pop().body.customerId).toBeNull();
    screen.customer = { id: 5, name: 'Asha' };
    screen.reprice();
    const priced = sent('/quote').pop();
    expect(priced.body.customerId).toBe(5);
    priced.reply.next({ grandTotal: 50, lines: [] });
    screen.sell();
    expect(sent('/pos/sales')[0].body.customerId).toBe(5);
    sent('/pos/sales')[0].reply.next({ id: 1, number: 'SI/1' });
    expect(screen.customer).toBeNull();
  });
});
