import { NO_ERRORS_SCHEMA, Pipe, PipeTransform } from '@angular/core';
import { ComponentFixture, fakeAsync, TestBed, tick } from '@angular/core/testing';
import { FormsModule } from '@angular/forms';
import { Subject } from 'rxjs';

import { ErpService } from '../../../services/erp.service';
import { ErpMedicineSearchComponent } from './erp-medicine-search.component';

@Pipe({ name: 'translate', standalone: false })
class KeyPipe implements PipeTransform {
  transform(key: string) {
    return key;
  }
}

describe('ErpMedicineSearchComponent', () => {
  let fixture: ComponentFixture<ErpMedicineSearchComponent>;
  let calls: { q: string; reply: Subject<any> }[];
  let picked: any[];
  let scanned: any[];
  let box: HTMLInputElement;
  const dolo = { productId: 1, name: 'Dolo 650', sku: 'DOLO650', price: 3, available: 120, match: 'TEXT' };
  const indolor = { productId: 2, name: 'Indolor gel', sku: 'IND1', price: 90, available: 4 };
  const doloDrops = { productId: 3, name: 'Dolo drops', sku: 'DOLOD', price: 40, available: 0 };

  beforeEach(() => {
    calls = [];
    picked = [];
    scanned = [];
    const getQuietly = (_: string, { q }: { q: string }) => {
      const reply = new Subject<any>();
      calls.push({ q, reply });
      return reply;
    };
    TestBed.configureTestingModule({
      imports: [FormsModule],
      declarations: [ErpMedicineSearchComponent, KeyPipe],
      providers: [{ provide: ErpService, useValue: { getQuietly } }],
      schemas: [NO_ERRORS_SCHEMA],
    });
    fixture = TestBed.createComponent(ErpMedicineSearchComponent);
    fixture.componentInstance.picked.subscribe(p => picked.push(p));
    fixture.componentInstance.scanned.subscribe(p => scanned.push(p));
    document.body.appendChild(fixture.nativeElement);
    fixture.detectChanges();
    box = fixture.nativeElement.querySelector('input');
  });

  afterEach(() => fixture.nativeElement.remove());

  const type = (text: string, wait = 200) => {
    box.value = text;
    box.dispatchEvent(new Event('input'));
    tick(wait);
    fixture.detectChanges();
  };
  const answer = (found: any[], call = calls[calls.length - 1]) => {
    call.reply.next(found);
    fixture.detectChanges();
  };
  const press = (key: string, options: KeyboardEventInit = {}) => {
    box.dispatchEvent(new KeyboardEvent('keydown', { key, ...options }));
    tick();
    fixture.detectChanges();
  };
  const names = () => Array.from<HTMLElement>(fixture.nativeElement.querySelectorAll('li b')).map(b => b.textContent);
  const highlighted = () => fixture.nativeElement.querySelector('.highlighted b')?.textContent;

  it('is ready for typing as soon as the counter is open', () => {
    expect(document.activeElement).toBe(box);
  });

  it('searches while the cashier types, once typing stops, from two letters', fakeAsync(() => {
    type('d');
    expect(calls.length).toBe(0);
    type('do', 100);
    type('dol', 100);
    expect(calls.length).toBe(0);
    type('dolo');
    expect(calls.map(c => c.q)).toEqual(['dolo']);
    answer([dolo]);
    expect(names()).toEqual(['Dolo 650']);
  }));

  it('ignores the answer to an earlier text', fakeAsync(() => {
    type('in');
    type('dolo');
    answer([indolor], calls[0]);
    expect(names()).toEqual([]);
    answer([dolo], calls[1]);
    expect(names()).toEqual(['Dolo 650']);
  }));

  it('keeps the order of the API and highlights the first that is in stock', fakeAsync(() => {
    type('dolo');
    answer([doloDrops, dolo, indolor]);
    expect(names()).toEqual(['Dolo drops', 'Dolo 650', 'Indolor gel']);
    expect(highlighted()).toBe('Dolo 650');
  }));

  it('shows the price of the unit that will be billed, and why a medicine was found', fakeAsync(() => {
    type('para');
    answer([{ ...dolo, genericName: 'Paracetamol', brand: 'Micro', baseUnit: 'TABLET', saleUnit: 'STRIP',
      units: [{ code: 'TABLET', factor: 1 }, { code: 'STRIP', factor: 15 }] }]);
    const row = fixture.nativeElement.querySelector('li').textContent;
    expect(row).toContain('₹45.00 / STRIP');
    expect(row).toContain('Paracetamol');
    type('micro');
    expect(fixture.componentInstance.about({ genericName: 'Paracetamol', brand: 'Micro' })).toBe('Micro');
  }));

  it('is worked with the keyboard: arrows choose, Enter picks and empties the box', fakeAsync(() => {
    type('dolo');
    answer([dolo, indolor]);
    press('ArrowDown');
    expect(highlighted()).toBe('Indolor gel');
    press('ArrowDown');
    expect(highlighted()).toBe('Dolo 650');
    press('ArrowUp');
    press('Enter');
    tick();
    expect(picked).toEqual([indolor]);
    expect(names()).toEqual([]);
    expect(fixture.componentInstance.text).toBe('');
  }));

  it('does not add a medicine that is out of stock', fakeAsync(() => {
    type('dolo');
    answer([doloDrops]);
    press('ArrowDown');
    press('Enter');
    fixture.nativeElement.querySelector('li').click();
    expect(picked).toEqual([]);
  }));

  it('never adds a medicine the cashier has not seen when Enter comes before the answer', fakeAsync(() => {
    type('dolo', 0);
    press('Enter');
    expect(calls.length).toBe(1);
    answer([dolo]);
    expect(picked.concat(scanned)).toEqual([]);
    expect(names()).toEqual(['Dolo 650']);
    press('Enter');
    expect(picked).toEqual([dolo]);
  }));

  it('adds an exact SKU at once, as a scanner enters it', fakeAsync(() => {
    type('dolo650', 0);
    press('Enter');
    const exact = { ...dolo, match: 'SKU' };
    answer([exact, indolor]);
    expect(scanned).toEqual([exact]);
    expect(picked).toEqual([]);
    expect(fixture.componentInstance.text).toBe('');
  }));

  it('keeps the cursor here after a scanned barcode, whether Enter comes before or after the answer', fakeAsync(() => {
    const strip = { ...dolo, match: 'BARCODE', saleUnit: 'STRIP' };
    type('8901234567890', 0);
    press('Enter');
    answer([strip]);
    type('8901234567890');
    answer([strip]);
    press('Enter');
    expect(scanned).toEqual([strip, strip]);
    expect(picked).toEqual([]);
  }));

  it('ignores a held Enter and the Enter that ends a composed letter', fakeAsync(() => {
    type('dolo');
    answer([dolo]);
    press('Enter', { repeat: true });
    press('Enter', { isComposing: true });
    expect(picked).toEqual([]);
  }));

  it('closes the list with Escape first, then empties the box', fakeAsync(() => {
    type('dolo');
    answer([dolo]);
    press('Escape');
    expect(names()).toEqual([]);
    expect(fixture.componentInstance.text).toBe('dolo');
    press('ArrowDown');
    expect(names()).toEqual(['Dolo 650']);
    press('Escape');
    press('Escape');
    expect(fixture.componentInstance.text).toBe('');
  }));

  it('says when nothing matches, and offers another try after a failure', fakeAsync(() => {
    type('xyz');
    answer([]);
    expect(fixture.nativeElement.textContent).toContain('no_results_found_for xyz');

    type('dolo');
    calls[1].reply.error({ status: 500 });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('UI.LOAD_FAILED');
    fixture.nativeElement.querySelector('.failed button').click();
    tick();
    expect(calls[2].q).toBe('dolo');
    answer([dolo]);
    expect(names()).toEqual(['Dolo 650']);
  }));

  it('goes on to the payment with Enter only when the box is empty, and leaves Ctrl+Enter alone', fakeAsync(() => {
    let finished = 0;
    fixture.componentInstance.finished.subscribe(() => finished++);
    press('Enter', { repeat: true });
    expect(finished).toBe(0);
    press('Enter');
    expect(finished).toBe(1);

    type('dolo');
    answer([dolo]);
    press('Enter', { ctrlKey: true });
    expect(picked).toEqual([]);
    press('Enter');
    expect(picked).toEqual([dolo]);
    expect(finished).toBe(1);
  }));
});
