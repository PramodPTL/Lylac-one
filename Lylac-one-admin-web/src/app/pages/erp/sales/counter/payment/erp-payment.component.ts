import { Component, ElementRef, EventEmitter, Input, Output } from '@angular/core';

import { Payment, settle } from './payments';

/** How the bill is paid: one method for all of it, or split between several. */
@Component({
  selector: 'ngx-erp-payment',
  templateUrl: './erp-payment.component.html',
  styleUrls: ['./erp-payment.component.scss'],
  standalone: false,
})
export class ErpPaymentComponent {
  /** Changed in place: the bill keeps them. */
  @Input() payments: Payment[] = [];
  /** What the bill comes to, or null while that is not known. */
  @Input() total: number = null;
  /** The pharmacy sells on credit. */
  @Input() creditSales = true;
  @Output() changed = new EventEmitter<void>();

  private readonly methods = [
    { code: 'CASH', label: 'ERP.SAL.CASH' },
    { code: 'UPI', label: 'UPI' },
    { code: 'CARD', label: 'ERP.SAL.CARD' },
    { code: 'CREDIT', label: 'ERP.SAL.ON_ACCOUNT' },
  ];

  constructor(private host: ElementRef<HTMLElement>) { }

  get offered() {
    return this.creditSales ? this.methods : this.methods.filter(m => m.code !== 'CREDIT');
  }

  /** Goes to the chosen method; the arrow keys change it. */
  focus() {
    this.host.nativeElement.querySelector<HTMLInputElement>('input:checked')?.focus();
  }

  /** Goes to the last amount: the payments do not come to the total. */
  focusAmount() {
    const amounts = this.host.nativeElement.querySelectorAll<HTMLInputElement>('.amount');
    amounts[amounts.length - 1]?.focus();
    amounts[amounts.length - 1]?.select();
  }

  split() {
    const method = this.payments.some(p => p.method === 'UPI') ? 'CASH' : 'UPI';
    this.payments.push({ method, amount: null, reference: '' });
    this.balance();
    setTimeout(() => this.focusAmount());
  }

  remove(i: number) {
    this.payments.splice(i, 1);
    this.balance();
    setTimeout(() => this.focus());
  }

  /** After an amount is typed, or a payment added or taken away, the others come to the rest of the bill. */
  balance(typed = -1) {
    if (this.total !== null) {
      settle(this.payments, this.total, typed);
    }
    this.changed.emit();
  }
}
