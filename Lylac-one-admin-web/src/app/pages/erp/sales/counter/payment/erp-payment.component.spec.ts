import { NO_ERRORS_SCHEMA, Pipe, PipeTransform } from '@angular/core';
import { ComponentFixture, fakeAsync, TestBed, tick } from '@angular/core/testing';
import { FormsModule } from '@angular/forms';

import { ErpPaymentComponent } from './erp-payment.component';
import { cashPayment, paidBy, settle } from './payments';

@Pipe({ name: 'translate', standalone: false })
class KeyPipe implements PipeTransform {
  transform(key: string) {
    return key;
  }
}

describe('ErpPaymentComponent', () => {
  let fixture: ComponentFixture<ErpPaymentComponent>;
  let screen: ErpPaymentComponent;

  const shown = () => {
    fixture.detectChanges();
    tick();
    fixture.detectChanges();
  };

  beforeEach(fakeAsync(() => {
    TestBed.configureTestingModule({
      imports: [FormsModule], declarations: [ErpPaymentComponent, KeyPipe], schemas: [NO_ERRORS_SCHEMA],
    });
    fixture = TestBed.createComponent(ErpPaymentComponent);
    screen = fixture.componentInstance;
    screen.payments = [cashPayment()];
    screen.total = 428;
    settle(screen.payments, 428);
    document.body.appendChild(fixture.nativeElement);
    shown();
  }));

  afterEach(() => fixture.nativeElement.remove());

  const all = <T extends HTMLElement = HTMLInputElement>(css: string) =>
    Array.from<T>(fixture.nativeElement.querySelectorAll(css));
  const amounts = () => screen.payments.map(p => p.amount);

  it('asks for the amount only when the bill is split', () => {
    expect(all('input[type=radio]').length).toBe(4);
    expect(all('.amount').length).toBe(0);
  });

  it('goes to the chosen method, and changes it', fakeAsync(() => {
    screen.focus();
    expect(document.activeElement).toBe(all('input[type=radio]')[0]);
    let changes = 0;
    screen.changed.subscribe(() => changes++);
    all('input[type=radio]')[1].click();
    shown();
    expect(screen.payments[0].method).toBe('UPI');
    expect(changes).toBe(1);
  }));

  it('does not offer credit when the pharmacy does not sell on credit', () => {
    fixture.componentRef.setInput('creditSales', false);
    fixture.detectChanges();
    expect(all('input[type=radio]').map(r => r.value)).toEqual(['CASH', 'UPI', 'CARD']);
  });

  it('keeps a split at the total, whichever amount is typed', fakeAsync(() => {
    all<HTMLButtonElement>('button').pop().click();
    shown();
    expect(screen.payments.map(p => p.method)).toEqual(['CASH', 'UPI']);
    expect(amounts()).toEqual([428, 0]);
    expect(document.activeElement).toBe(all('.amount')[1]);

    const type = (i: number, value: string) => {
      all('.amount')[i].value = value;
      all('.amount')[i].dispatchEvent(new Event('input'));
      all('.amount')[i].dispatchEvent(new Event('change'));
      shown();
    };
    type(1, '100.10');
    expect(amounts()).toEqual([327.9, 100.1]);
    type(0, '28');
    expect(amounts()).toEqual([28, 400]);
    // too much: the screen shows what was typed, and the bill cannot be completed
    type(0, '500');
    expect(amounts()).toEqual([500, 0]);
    expect(paidBy(screen.payments)).not.toBe(428);

    all<HTMLButtonElement>('.fields button')[1].click();
    shown();
    expect(amounts()).toEqual([428]);
  }));

  it('moves the last payment when the total changes', () => {
    const payments = [{ ...cashPayment(), amount: 100 }, { ...cashPayment(), method: 'UPI', amount: 328 }];
    settle(payments, 150.5);
    expect(payments.map(p => p.amount)).toEqual([100, 50.5]);
  });
});
