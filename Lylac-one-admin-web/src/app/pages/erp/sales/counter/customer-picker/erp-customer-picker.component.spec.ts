import { fakeAsync, tick } from '@angular/core/testing';
import { Subject } from 'rxjs';

import { ErpCustomerPickerComponent } from './erp-customer-picker.component';

describe('ErpCustomerPickerComponent', () => {
  let searches: { q: string; reply: Subject<any> }[];
  let posts: { body: any; reply: Subject<any> }[];
  let toastr: any;
  let chosen: any[];
  let picker: ErpCustomerPickerComponent;
  const asha = { id: 5, name: 'Asha Verma', phone: '9800000001', active: true };
  const ashok = { id: 6, name: 'Ashok Shah', phone: '9800000002', active: true };

  beforeEach(() => {
    searches = [];
    posts = [];
    chosen = [];
    toastr = { error: jasmine.createSpy('error') };
    const erp = {
      can: () => true,
      getQuietly: (_: string, { q }: any) => {
        const reply = new Subject<any>();
        searches.push({ q, reply });
        return reply;
      },
      post: (_: string, body: any) => {
        const reply = new Subject<any>();
        posts.push({ body, reply });
        return reply;
      },
    };
    picker = new ErpCustomerPickerComponent(erp as any, toastr, { instant: (k: string) => k } as any,
      { markForCheck: () => {} } as any, { nativeElement: document.createElement('div') });
    picker.customerChange.subscribe(c => chosen.push(c));
    picker.ngOnInit();
  });

  const type = (text: string, wait = 200) => {
    picker.text = text;
    picker.typed();
    tick(wait);
  };
  const press = (key: string) => {
    picker.onKey(new KeyboardEvent('keydown', { key }));
    tick();
  };

  it('searches while typing, and ignores the answer to an earlier text', fakeAsync(() => {
    type('as', 100);
    type('ash');
    type('asho');
    expect(searches.map(s => s.q)).toEqual(['ash', 'asho']);
    searches[0].reply.next([asha, ashok]);
    expect(picker.found).toEqual([]);
    searches[1].reply.next([ashok]);
    expect(picker.found).toEqual([ashok]);
  }));

  it('offers no walk-in account and no customer that is switched off', fakeAsync(() => {
    type('as');
    searches[0].reply.next([{ id: 1, name: 'Walk-in', walkIn: true }, { ...ashok, active: false }, asha]);
    expect(picker.found).toEqual([asha]);
  }));

  it('is worked with the keyboard, and Enter before the answer chooses nobody', fakeAsync(() => {
    type('ash');
    press('Enter');
    expect(chosen).toEqual([]);
    searches[0].reply.next([asha, ashok]);
    press('ArrowDown');
    press('Enter');
    expect(chosen).toEqual([ashok]);
    expect(picker.text).toBe('');
  }));

  it('empties a name that was typed but not chosen, so the bill does not look like that customer’s', fakeAsync(() => {
    type('ash');
    picker.onFocusOut({ relatedTarget: document.body } as any);
    expect(picker.text).toBe('');
    expect(chosen).toEqual([]);
  }));

  it('adds a customer once, from what was typed, and chooses them', fakeAsync(() => {
    picker.text = '98000 00003';
    picker.startAdding();
    expect(picker.adding).toEqual({ name: '', phone: '98000 00003' });
    picker.save();
    expect(posts.length).toBe(0);

    picker.adding.name = ' Ravi ';
    picker.save();
    picker.save();
    expect(posts.map(p => p.body)).toEqual([{ name: 'Ravi', phone: '98000 00003' }]);
    const ravi = { id: 7, name: 'Ravi' };
    posts[0].reply.next(ravi);
    tick();
    expect(chosen).toEqual([ravi]);
    expect(picker.adding).toBeNull();
  }));

  it('keeps the form when the customer cannot be saved', fakeAsync(() => {
    picker.text = 'Ravi';
    picker.startAdding();
    picker.save();
    posts[0].reply.error({ error: { message: 'down' } });
    tick();
    expect(picker.adding).toEqual({ name: 'Ravi', phone: '' });
    expect(picker.saving).toBeFalse();
    expect(toastr.error).toHaveBeenCalledWith('down');
  }));
});
