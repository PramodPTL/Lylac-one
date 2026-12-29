import { fakeAsync, tick } from '@angular/core/testing';
import { Subject } from 'rxjs';

import { ErpComboboxComponent } from './erp-combobox.component';

describe('ErpComboboxComponent', () => {
  let box: ErpComboboxComponent;
  let searches: { q: string; reply: Subject<any> }[];
  let picked: any[];
  let added: string[];
  const dolo = { name: 'Dolo 650' };
  const doxy = { name: 'Doxy 100' };

  const start = (inputs: Partial<ErpComboboxComponent> = {}) => {
    searches = [];
    picked = [];
    added = [];
    box = new ErpComboboxComponent({ markForCheck: () => { } } as any);
    box.box = { nativeElement: document.createElement('input') };
    box.find = q => {
      const reply = new Subject<any>();
      searches.push({ q, reply });
      return reply;
    };
    Object.assign(box, inputs);
    box.picked.subscribe(p => picked.push(p));
    box.add.subscribe(a => added.push(a));
    box.ngOnInit();
    box.onFocus();
  };
  const press = (key: string) => {
    const event = new KeyboardEvent('keydown', { key, cancelable: true });
    box.key(event);
    tick();
    return event;
  };

  it('waits for a pause in typing and ignores the answer to an earlier text', fakeAsync(() => {
    start();
    box.type('d');
    tick(300);
    expect(searches.length).toBe(0);
    box.type('do');
    tick(100);
    box.type('dol');
    tick(250);
    box.type('dolo');
    tick(250);
    expect(searches.map(s => s.q)).toEqual(['dol', 'dolo']);
    searches[0].reply.next([doxy]);
    expect(box.found).toEqual([]);
    searches[1].reply.next([dolo]);
    expect(box.found).toEqual([dolo]);
    box.ngOnDestroy();
  }));

  it('is used with the arrows, Enter and Esc, and leaves Tab alone', fakeAsync(() => {
    start();
    box.type('do');
    tick(250);
    searches[0].reply.next([dolo, doxy]);
    expect(box.highlighted).toBe(0);
    press('ArrowDown');
    expect(box.highlighted).toBe(1);
    expect(press('Tab').defaultPrevented).toBeFalse();
    press('Escape');
    expect(box.open).toBeFalse();
    press('ArrowDown');
    tick(250);
    searches[1].reply.next([dolo, doxy]);
    press('ArrowUp');
    expect(box.highlighted).toBe(1);
    expect(press('Enter').defaultPrevented).toBeTrue();
    expect(picked).toEqual([doxy]);
    expect(box.text).toBe('Doxy 100');
    box.ngOnDestroy();
  }));

  it('offers to add what was not found, only where that is allowed', fakeAsync(() => {
    start({ addKey: 'ADD' });
    box.type(' newmed ');
    tick(250);
    expect(box.canAdd).toBeFalse();
    searches[0].reply.next([]);
    expect(box.canAdd).toBeTrue();
    press('Enter');
    expect(added).toEqual(['newmed']);
    box.ngOnDestroy();

    start();
    box.type('newmed');
    tick(250);
    searches[0].reply.next([]);
    expect(box.canAdd).toBeFalse();
    press('Enter');
    expect(added).toEqual([]);
    box.ngOnDestroy();
  }));

  it('says when the text left behind is no record, and keeps an earlier choice', () => {
    start();
    box.type('dolo');
    box.leave();
    expect(box.unmatched).toBeTrue();
    expect(box.text).toBe('dolo');
    box.selected = dolo;
    expect(box.unmatched).toBeFalse();
    box.type('something');
    box.leave();
    expect(box.text).toBe('Dolo 650');
    box.ngOnDestroy();
  });

  it('lets any text stand in a free box: Enter chooses a suggestion only after an arrow', fakeAsync(() => {
    start({ free: true, minLetters: 0 });
    box.type('B1');
    tick(250);
    searches[searches.length - 1].reply.next([dolo]);
    expect(press('Enter').defaultPrevented).toBeFalse();
    expect(picked).toEqual([]);
    press('ArrowDown');
    press('Enter');
    expect(picked).toEqual([dolo]);
    box.type('NEW');
    box.leave();
    expect(box.text).toBe('NEW');
    expect(box.unmatched).toBeFalse();
    box.ngOnDestroy();
  }));

  it('closes and drops its search when the parent chooses a record, as after adding one', fakeAsync(() => {
    start();
    box.type('dolo');
    box.leave();
    box.onFocus();
    tick(250);
    box.selected = dolo;
    expect(box.open).toBeFalse();
    searches[0].reply.next([doxy]);
    expect(box.open).toBeFalse();
    expect(box.text).toBe('Dolo 650');
    box.ngOnDestroy();
  }));

  it('does not open after the cursor has gone on to another field', fakeAsync(() => {
    start();
    box.type('dolo');
    box.leave();
    tick(250);
    searches[0].reply.next([dolo]);
    expect(box.open).toBeFalse();
    box.ngOnDestroy();
  }));
});
