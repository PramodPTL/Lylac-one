import { Tone } from '../ui/status-badge/status-badge.component';

/** The order steps in working order (ADR 0020); the names are the backend's OrderStatus values. */
export const ORDER_STATUSES = [
  'ORDERED', 'PROCESSED', 'OUT_FOR_DELIVERY', 'READY_FOR_PICKUP', 'DELIVERED', 'CANCELED', 'REFUNDED',
] as const;

export const orderStatusTone = (status: string): Tone => {
  switch (status) {
    case 'DELIVERED': return 'success';
    case 'CANCELED':
    case 'REFUNDED': return 'danger';
    case 'ORDERED':
    case 'PROCESSED':
    case 'OUT_FOR_DELIVERY':
    case 'READY_FOR_PICKUP': return 'pending';
    default: return 'neutral';
  }
};

/**
 * The API compares the text with the first and with the last name, each on its own and with exact
 * capitals. So one word is sent, with a capital first letter if it was typed without any.
 */
const oneName = (text: string): string => {
  const word = text.split(/\s+/)[0];
  return word === word.toLowerCase() ? word.charAt(0).toUpperCase() + word.slice(1) : word;
};

/** One search text as the filter of GET /private/orders that fits it: phone, email, order number or name. */
export const orderSearch = (text: string): { id?: string; phone?: string; email?: string; name?: string } => {
  const value = (text || '').trim();
  const digits = value.replace(/[\s()+-]/g, '');
  if (!value) {
    return {};
  }
  if (value.includes('@')) {
    return { email: value };
  }
  if (/^\d{10,}$/.test(digits)) {
    // the last ten digits, so a number typed with +91 finds one saved without it
    return { phone: digits.slice(-10) };
  }
  const id = value.replace(/^#/, '');
  return /^\d+$/.test(id) ? { id } : { name: oneName(value) };
};

export interface OrderStep {
  status: string;
  /** Translation key of the button. */
  label: string;
  look: 'primary' | 'basic' | 'danger';
  /** Translation key of the text to confirm first, for steps that are hard to undo. */
  confirm?: string;
}

/** The buttons for the steps the API allows next: the usual one stands out and comes last. */
export const orderSteps = (status: string, next: string[] | null, deliveryMethod?: string): OrderStep[] => {
  const unusual = deliveryMethod === 'PICKUP' ? 'OUT_FOR_DELIVERY' : 'READY_FOR_PICKUP';
  const steps = (next || []).map((to): OrderStep => {
    if (to === 'CANCELED' || to === 'REFUNDED') {
      return { status: to, label: `ORDER_STEP.${to}`, look: 'danger', confirm: `ORDER_STEP.${to}_TEXT` };
    }
    if (status === 'OUT_FOR_DELIVERY' && to === 'PROCESSED') {
      return { status: to, label: 'ORDER_STEP.BACK', look: 'basic' };
    }
    return {
      status: to, label: `ORDER_STEP.${to}`, look: to === unusual ? 'basic' : 'primary',
      ...(to === 'DELIVERED' ? { confirm: 'ORDER_STEP.DELIVERED_TEXT' } : {}),
    };
  });
  const rank = { danger: 0, basic: 1, primary: 2 };
  return steps.sort((a, b) => rank[a.look] - rank[b.look]);
};
