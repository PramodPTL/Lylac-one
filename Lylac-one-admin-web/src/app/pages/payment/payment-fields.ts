export interface PaymentField {
  /** Name of the module's integration key. */
  name: string;
  label: string;
  type: 'text' | 'secret' | 'html' | 'choice';
  required?: boolean;
  options?: string[];
}

const TRANSACTION: PaymentField =
  { name: 'transaction', label: 'TRANSACTION', type: 'choice', options: ['AUTHORIZECAPTURE', 'SALE'] };
const KEYS: PaymentField[] = [
  { name: 'secretKey', label: 'SECRET_KEY', type: 'secret', required: true },
  { name: 'publishableKey', label: 'PUBLISHABLE_KEY', type: 'text', required: true },
  TRANSACTION,
];

/**
 * What each payment module needs besides on/off and default. A module that is not here has no form.
 * Paying offline (cash on delivery, at the pharmacy; ADR 0008) needs nothing more.
 */
export const PAYMENT_FIELDS: Record<string, PaymentField[]> = {
  cod: [],
  payatpharmacy: [],
  // the API refuses a money order without an address, also while it is off
  moneyorder: [{ name: 'address', label: 'ADDRESS', type: 'html', required: true }],
  stripe: KEYS,
  paytm: KEYS,
  beanstream: [
    { name: 'merchantid', label: 'MERCHANT_ID', type: 'text', required: true },
    { name: 'username', label: 'USERNAME', type: 'text', required: true },
    { name: 'password', label: 'PASSWORD', type: 'secret', required: true },
    TRANSACTION,
  ],
};
