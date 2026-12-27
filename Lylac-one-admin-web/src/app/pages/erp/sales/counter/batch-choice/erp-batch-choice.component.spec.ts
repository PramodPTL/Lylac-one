import { Subject } from 'rxjs';

import { ErpBatchChoiceComponent } from './erp-batch-choice.component';

describe('ErpBatchChoiceComponent', () => {
  let reply: Subject<any>;
  let getQuietly: jasmine.Spy;
  let choice: ErpBatchChoiceComponent;

  beforeEach(() => {
    getQuietly = jasmine.createSpy('getQuietly').and.callFake(() => reply = new Subject<any>());
    const host = { nativeElement: document.createElement('div') };
    choice = new ErpBatchChoiceComponent({ getQuietly } as any, { markForCheck: () => {} } as any, host);
    choice.productId = 4;
    choice.ngOnInit();
  });

  it('offers only batches that can be sold, in the order the API gives', () => {
    expect(getQuietly).toHaveBeenCalledOnceWith('/inventory/batches', { productId: 4 });
    reply.next([{ id: 1, available: 0 }, { id: 2, available: 6 }, { id: 3, available: 20 }]);
    expect(choice.batches.map(b => b.id)).toEqual([2, 3]);
    expect(choice.state).toBe('ready');
  });

  it('moves through the list with the arrow keys and stops at its ends', () => {
    const list = document.createElement('div');
    list.innerHTML = '<button>1</button><button>2</button>';
    document.body.append(list);
    choice = new ErpBatchChoiceComponent({ getQuietly } as any, null, { nativeElement: list });
    const rows = list.querySelectorAll('button');
    const key = new KeyboardEvent('keydown', { cancelable: true });
    rows[0].focus();
    choice.move(key, 1);
    expect(document.activeElement).toBe(rows[1]);
    expect(key.defaultPrevented).toBeTrue();
    choice.move(key, 1);
    expect(document.activeElement).toBe(rows[1]);
    choice.move(key, -1);
    choice.move(key, -1);
    expect(document.activeElement).toBe(rows[0]);
    list.remove();
  });

  it('gives the stock in the unit of the line, with what is left over', () => {
    expect(choice.stock({ available: 12 }).trim()).toBe('12');
    choice.unit = 'STRIP';
    choice.factor = 10;
    choice.baseUnit = 'TABLET';
    expect(choice.stock({ available: 40 })).toBe('4 STRIP');
    expect(choice.stock({ available: 45 })).toBe('4 STRIP + 5 TABLET');
    expect(choice.stock({ available: 8 })).toBe('8 TABLET');
  });

  it('can be tried again after a failure', () => {
    reply.error({ status: 500 });
    expect(choice.state).toBe('failed');
    choice.load();
    reply.next([{ id: 2, available: 6 }]);
    expect(choice.state).toBe('ready');
  });
});
