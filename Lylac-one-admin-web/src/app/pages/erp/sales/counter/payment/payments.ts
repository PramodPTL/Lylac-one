/** One way the customer pays, and how much of the bill with it. */
export interface Payment {
  method: string;
  amount: number;
  reference: string;
}

export const cashPayment = (): Payment => ({ method: 'CASH', amount: null, reference: '' });

export const paise = (rupees: any): number => Math.round((+rupees || 0) * 100);

export const paidBy = (payments: Payment[]): number => payments.reduce((sum, p) => sum + paise(p.amount), 0) / 100;

/**
 * Makes the payments come to the total: the last one takes what the others leave, or the one before it when
 * the cashier has just typed the last. It never goes below 0, so too much typed in the others still shows.
 */
export const settle = (payments: Payment[], total: number, typed = -1) => {
  const last = payments.length - 1;
  const rest = payments[typed === last && last > 0 ? last - 1 : last];
  const others = payments.reduce((sum, p) => sum + (p === rest ? 0 : paise(p.amount)), 0);
  rest.amount = Math.max(paise(total) - others, 0) / 100;
};
