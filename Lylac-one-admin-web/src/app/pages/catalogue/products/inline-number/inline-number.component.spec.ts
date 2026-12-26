import { TestBed } from '@angular/core/testing';

import { adminTestingModule } from '../../../../../testing/admin-testing';
import { InlineNumberComponent } from './inline-number.component';

describe('InlineNumberComponent', () => {
  const open = (inputs: Partial<InlineNumberComponent> = {}) => {
    TestBed.configureTestingModule(adminTestingModule(InlineNumberComponent));
    const fixture = TestBed.createComponent(InlineNumberComponent);
    Object.entries({ value: 12, ...inputs }).forEach(([name, value]) => fixture.componentRef.setInput(name, value));
    const changes: number[] = [];
    fixture.componentInstance.changed.subscribe(value => changes.push(value));
    fixture.detectChanges();
    const el: HTMLElement = fixture.nativeElement;
    const type = (text: string, key: string) => {
      el.querySelector('button').click();
      fixture.detectChanges();
      el.querySelector('input').value = text;
      el.querySelector('input').dispatchEvent(new KeyboardEvent('keydown', { key }));
      fixture.detectChanges();
    };
    return { changes, el, type, render: () => fixture.detectChanges() };
  };

  it('saves on Enter, once, and only a changed number', () => {
    const { changes, el, type } = open();
    type('15', 'Enter');
    expect(changes).toEqual([15]);
    expect(el.querySelector('input')).toBeNull();
    type('12', 'Enter');
    expect(changes).toEqual([15]);
  });

  it('drops the number on Esc', () => {
    const { changes, el, type } = open();
    type('15', 'Escape');
    expect([changes, !!el.querySelector('button')]).toEqual([[], true]);
  });

  it('refuses text, negative and broken numbers and stays open', () => {
    const { changes, el, type, render } = open({ rule: 'RULE' });
    ['', '-1', '1.5'].forEach(text => {
      type(text, 'Enter');
      expect(el.textContent).toContain('RULE');
      el.querySelector('input').dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
      render();
    });
    expect(changes).toEqual([]);
  });

  it('takes decimals for a price', () => {
    const { changes, type } = open({ decimals: true, min: 0.01 });
    type('99.5', 'Enter');
    expect(changes).toEqual([99.5]);
  });
});
