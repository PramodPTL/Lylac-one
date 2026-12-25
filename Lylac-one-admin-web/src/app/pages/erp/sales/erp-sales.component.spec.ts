import { ElementRef } from '@angular/core';
import { discardPeriodicTasks, fakeAsync, flush, tick } from '@angular/core/testing';
import { of, Subject } from 'rxjs';

import { ErpSalesComponent } from './erp-sales.component';

describe('ErpSalesComponent counter', () => {
  const crocin = { productId: 1, name: 'Crocin', available: 5 };
  const quote = { lines: [], grandTotal: 150, prescriptionNeeded: false };
  const key = () => jasmine.createSpyObj<Event>('event', ['preventDefault']);
  let erp: any;
  let component: ErpSalesComponent;

  beforeEach(() => {
    erp = jasmine.createSpyObj('erp', ['get', 'post', 'can']);
    erp.can.and.returnValue(true);
    const answers = { products: [crocin], session: { open: false } };
    erp.get.and.callFake((path: string) => of(answers[path.split('/').pop()] || []));
    erp.post.and.returnValue(of(quote));
    component = new ErpSalesComponent(erp, jasmine.createSpyObj('toastr', ['success', 'error']),
      jasmine.createSpyObj('translate', ['instant']), new ElementRef(document.createElement('div')));
    component.ngOnInit();
  });

  afterEach(() => component.ngOnDestroy());

  const searches = () => erp.get.calls.allArgs().filter(a => a[0].endsWith('products'));

  it('searches once, after typing pauses', fakeAsync(() => {
    component.onSearch('cr');
    tick(100);
    component.onSearch('cro');
    tick(200);
    expect(searches().length).toBe(1);
    expect(component.found).toEqual([crocin]);
    discardPeriodicTasks();
  }));

  it('adds the match when Enter comes before the results', fakeAsync(() => {
    component.onSearch('cro');
    component.onSearchNext(key());
    expect(component.cart.length).toBe(0);
    tick(200);
    flush();
    discardPeriodicTasks();
    expect(component.cart.map(l => l.productId)).toEqual([1]);
    expect(component.search).toBe('');
    expect(component.payments[0].amount).toBe(150);
  }));

  it('ignores a price that arrives after a newer one', () => {
    const first = new Subject<any>();
    erp.post.and.returnValues(first, of({ ...quote, grandTotal: 300 }));
    component.cart = [{ productId: 1, quantity: 1 }];
    component.reprice();
    component.reprice();
    first.next(quote);
    expect(component.quote.grandTotal).toBe(300);
  });

  it('sends a sale once even if the button is pressed twice', () => {
    const answer = new Subject<any>();
    component.session = { id: 7 };
    component.cart = [{ productId: 1, quantity: 1 }];
    component.reprice();
    erp.post.calls.reset();
    erp.post.and.returnValue(answer);
    component.sell();
    component.sell();
    expect(erp.post).toHaveBeenCalledTimes(1);
  });
});
