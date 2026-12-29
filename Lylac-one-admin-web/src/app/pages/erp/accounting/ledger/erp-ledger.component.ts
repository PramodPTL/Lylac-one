import { Component, EventEmitter, Input, OnChanges, OnDestroy, Output } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';
import { Subscription } from 'rxjs';

import { asList } from '../../../shared/utils/as-list';
import { ErpService } from '../../services/erp.service';

/** What the documents that post to the books are called on screen; another source shows its code. */
export const VOUCHERS = ['SALES_INVOICE', 'SALES_RETURN', 'PURCHASE_INVOICE', 'PURCHASE_RETURN', 'PAYMENT', 'EXPENSE',
  'EXPENSE_PAYMENT', 'CASH_TRANSFER', 'CASH_CLOSING', 'CASH_BANK_OPENING', 'INVENTORY_MOVEMENT', 'EXPIRY_RETURN',
  'EXPIRY_CREDIT', 'CUSTOMER_OPENING', 'SUPPLIER_OPENING', 'OPENING_IMPORT', 'MANUAL', 'REVERSAL'];

/** The most lines the API answers for one ledger. */
const MOST_LINES = 2000;

const sum = (amounts: any[]): number => amounts.reduce((s, a) => s + Math.round((Number(a) || 0) * 100), 0) / 100;

/**
 * The ledger of one account (plan V3.6): opening balance, every entry with the balance after it, the totals
 * of the period and the closing balance. The balances are the API's; this screen only says on which side,
 * debit or credit, each one stands.
 */
@Component({
  selector: 'ngx-erp-ledger',
  templateUrl: './erp-ledger.component.html',
  styleUrls: ['./erp-ledger.component.scss'],
  standalone: false,
})
export class ErpLedgerComponent implements OnChanges, OnDestroy {
  /** The chart of accounts. */
  @Input() accounts: any[] = [];
  @Input() account: number = null;

  @Output() accountChange = new EventEmitter<number>();

  accountId: number = null;
  /** Empty until the first answer: the API then chooses this month so far. */
  from = '';
  to = '';
  ledger: any = null;
  debit = 0;
  credit = 0;
  loading = false;
  failed = false;
  private reading: Subscription;

  constructor(private erp: ErpService, private translate: TranslateService) { }

  /** From a day after To: nothing is asked for. */
  get backwards(): boolean {
    return !!this.from && !!this.to && this.from > this.to;
  }

  /** The list was cut off, so its closing balance is that of the last line shown. */
  get cut(): boolean {
    return this.ledger?.rows.length >= MOST_LINES;
  }

  ngOnChanges() {
    if (this.account && this.account !== this.accountId) {
      this.accountId = this.account;
      this.load();
    }
  }

  ngOnDestroy() {
    this.reading?.unsubscribe();
  }

  choose(id: number) {
    this.accountId = id;
    this.ledger = null;
    this.accountChange.emit(id);
    this.load();
  }

  load() {
    if (!this.accountId || this.backwards) {
      return;
    }
    this.loading = true;
    this.failed = false;
    this.reading?.unsubscribe();
    const period = { ...(this.from ? { from: this.from } : {}), ...(this.to ? { to: this.to } : {}) };
    this.reading = this.erp.getQuietly(`/accounting/ledger/${this.accountId}`, period).subscribe(l => {
      this.ledger = { ...l, rows: asList(l.rows) };
      this.from = l.from;
      this.to = l.to;
      this.debit = sum(this.ledger.rows.map((r: any) => r.debit));
      this.credit = sum(this.ledger.rows.map((r: any) => r.credit));
      this.loading = false;
    }, () => {
      this.ledger = null;
      this.loading = false;
      this.failed = true;
    });
  }

  /**
   * The side a balance stands on. The API counts it in the account's own direction: assets and expenses
   * grow with debits, the others with credits.
   */
  side(balance: number): 'Dr' | 'Cr' | '' {
    const type = this.accounts.find(a => a.id === this.ledger?.accountId)?.type;
    if (!type || !Number(balance)) {
      return '';
    }
    return (Number(balance) > 0) === (type === 'ASSET' || type === 'EXPENSE') ? 'Dr' : 'Cr';
  }

  size(balance: number): number {
    return Math.abs(Number(balance) || 0);
  }

  voucher(source: string): string {
    return VOUCHERS.includes(source) ? this.translate.instant('ERP.ACC.VOUCHER.' + source) : source;
  }
}
