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

  it('can be tried again after a failure', () => {
    reply.error({ status: 500 });
    expect(choice.state).toBe('failed');
    choice.load();
    reply.next([{ id: 2, available: 6 }]);
    expect(choice.state).toBe('ready');
  });
});
