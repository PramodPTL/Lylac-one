import { Payment } from './payment/payments';

/**
 * The open bill, so that a reload or a visit to another screen does not lose it. Its key comes back with it:
 * a sale sent before the reload is not made a second time. Who the customer is stays out, except the id, and
 * so do prescription details and payment references.
 */
export interface BillDraft {
  key: string;
  lines: any[];
  customerId: number;
  payments: Pick<Payment, 'method' | 'amount'>[];
  /** The sale was sent and never answered. */
  unconfirmed: boolean;
}

const nameOf = (sessionId: number) => `erp-counter-bill-${sessionId}`;

/** Kept in this browser tab for one counter session, or forgotten when there is no bill. */
export const keepDraft = (sessionId: number, draft: BillDraft | null) => {
  try {
    if (draft) {
      sessionStorage.setItem(nameOf(sessionId), JSON.stringify(draft));
    } else {
      sessionStorage.removeItem(nameOf(sessionId));
    }
  } catch {
    // a browser that stores nothing: the bill is on screen only
  }
};

export const readDraft = (sessionId: number): BillDraft | null => {
  try {
    const draft = JSON.parse(sessionStorage.getItem(nameOf(sessionId)));
    return draft?.key && draft.lines?.length && draft.payments?.length ? draft : null;
  } catch {
    return null;
  }
};
