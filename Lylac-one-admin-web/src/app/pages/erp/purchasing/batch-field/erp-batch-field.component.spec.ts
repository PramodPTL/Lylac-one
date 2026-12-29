import { Subject } from 'rxjs';

import { ErpBatchFieldComponent } from './erp-batch-field.component';

describe('ErpBatchFieldComponent', () => {
  let field: ErpBatchFieldComponent;
  let asked: { params: any; reply: Subject<any> }[];
  let known: any[];
  const b1 = { batchNo: 'B1', mrp: 2 };

  beforeEach(() => {
    asked = [];
    known = [];
    field = new ErpBatchFieldComponent({
      getQuietly: (path: string, params: any) => {
        expect(path).toBe('/inventory/batches/suggestions');
        const reply = new Subject<any>();
        asked.push({ params, reply });
        return reply;
      },
    } as any);
    field.known.subscribe(k => known.push(k));
    field.productId = 7;
  });

  it('asks only for the batches of the chosen product, and for none before one is chosen', () => {
    field.find('b').subscribe();
    expect(asked[0].params).toEqual({ productId: 7, q: 'b' });
    field.productId = null;
    let found: any[];
    field.find('b').subscribe(f => found = f);
    expect(found).toEqual([]);
    expect(asked.length).toBe(1);
  });

  it('tells the bill which existing batch has the typed number, whatever its case', () => {
    field.type('b1');
    expect(known).toEqual([undefined]);
    field.find('b1').subscribe();
    asked[0].reply.next([b1, { batchNo: 'B12' }]);
    expect(known).toEqual([undefined, b1]);
    field.type('b1x');
    field.find('b1x').subscribe();
    asked[1].reply.next([]);
    expect(known).toEqual([undefined, b1, undefined, null]);
  });

  it('ignores an answer about an earlier number or product', () => {
    field.type('b1');
    field.find('b1').subscribe();
    field.type('b2');
    asked[0].reply.next([b1]);
    expect(known).toEqual([undefined, undefined]);
    field.find('b2').subscribe();
    field.productId = 8;
    asked[1].reply.next([{ batchNo: 'B2' }]);
    expect(known).toEqual([undefined, undefined]);
  });

  it('looks the number up again among the batches of another product', () => {
    field.batchNo = 'B1';
    field.productId = 8;
    field.ngOnChanges({ productId: { firstChange: false } as any });
    expect(asked[0].params).toEqual({ productId: 8, q: 'B1' });
    asked[0].reply.error({ status: 500 });
    expect(known).toEqual([null]);
  });
});
