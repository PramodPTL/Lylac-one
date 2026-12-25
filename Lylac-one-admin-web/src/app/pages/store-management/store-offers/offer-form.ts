/**
 * Store offers (storefront plan R3, §9.2): the form's plain logic, kept apart from Angular so it
 * can be tested on its own. The API checks every rule again; this only helps the admin get it right.
 */

export type OfferKind = 'PERCENT' | 'FLAT';

export interface Offer {
  id?: number;
  code: string;
  title: string;
  terms?: string | null;
  kind: OfferKind;
  value: number;
  minOrder?: number | null;
  maxDiscount?: number | null;
  /** yyyy-MM-ddTHH:mm, India time. */
  startsAt: string;
  endsAt: string;
  totalLimit?: number | null;
  customerLimit?: number | null;
  categoryIds?: number[];
  status?: 'ACTIVE' | 'ENDED';
  usedCount?: number;
  locked?: boolean;
  live?: boolean;
}

export const CODE_PATTERN = /^[A-Z0-9]{3,20}$/;
export const MAX_PERCENT = 90;

const money = (value: number): number => Math.round(value * 100) / 100;

const amountOrNull = (value: unknown): number | null => {
  if (value === null || value === undefined || value === '') {
    return null;
  }
  const n = Number(value);
  return Number.isFinite(n) ? n : null;
};

const wholeOrNull = (value: unknown): number | null => {
  const n = amountOrNull(value);
  return n === null ? null : Math.trunc(n);
};

/** The body the API takes, from the form's values: the code in capitals, empty amounts as null. */
export const toOfferBody = (v: any): Offer => ({
  code: String(v.code || '').trim().toUpperCase(),
  title: String(v.title || '').trim(),
  terms: String(v.terms || '').trim() || null,
  kind: v.kind === 'FLAT' ? 'FLAT' : 'PERCENT',
  value: Number(v.value),
  minOrder: amountOrNull(v.minOrder),
  maxDiscount: v.kind === 'FLAT' ? null : amountOrNull(v.maxDiscount),
  startsAt: v.startsAt,
  endsAt: v.endsAt,
  totalLimit: wholeOrNull(v.totalLimit),
  customerLimit: wholeOrNull(v.customerLimit),
  categoryIds: Array.isArray(v.categoryIds) ? v.categoryIds.map(Number) : [],
  status: v.status === 'ENDED' ? 'ENDED' : 'ACTIVE',
});

/** The first problem with the form, as a translation key, or null when it can be sent. */
export const offerProblem = (o: Offer): string | null => {
  if (!CODE_PATTERN.test(o.code)) {
    return 'OFFERS.RULE_CODE';
  }
  if (!o.title || o.title.length > 80) {
    return 'OFFERS.RULE_TITLE';
  }
  if (o.terms && o.terms.length > 500) {
    return 'OFFERS.RULE_TERMS';
  }
  if (!(o.value > 0) || money(o.value) !== o.value) {
    return 'OFFERS.RULE_VALUE';
  }
  if (o.kind === 'PERCENT' && o.value > MAX_PERCENT) {
    return 'OFFERS.RULE_PERCENT';
  }
  if (o.minOrder !== null && o.minOrder !== undefined && o.minOrder < 0) {
    return 'OFFERS.RULE_MIN';
  }
  if (o.maxDiscount !== null && o.maxDiscount !== undefined && !(o.maxDiscount > 0)) {
    return 'OFFERS.RULE_MAX';
  }
  if (!o.startsAt || !o.endsAt || !(o.endsAt > o.startsAt)) {
    return 'OFFERS.RULE_DATES';
  }
  if ((o.totalLimit !== null && o.totalLimit !== undefined && o.totalLimit < 1)
    || (o.customerLimit !== null && o.customerLimit !== undefined && o.customerLimit < 1)) {
    return 'OFFERS.RULE_LIMITS';
  }
  return null;
};

export interface WorkedExample {
  /** The cart the example uses: one eligible line. */
  cart: number;
  /** Whether that cart meets the minimum order. */
  qualifies: boolean;
  discount: number;
  pays: number;
}

/**
 * A worked example for the form: a cart of the minimum order (or ₹1,000 when there is none), all of
 * it eligible. Percent rounds half up to paise, flat is never more than the cart, the cap holds.
 */
export const workedExample = (
  o: Pick<Offer, 'kind' | 'value' | 'minOrder' | 'maxDiscount'>,
): WorkedExample | null => {
  if (!(Number(o.value) > 0)) {
    return null;
  }
  const cart = o.minOrder && o.minOrder > 0 ? o.minOrder : 1000;
  let discount = o.kind === 'FLAT' ? Math.min(Number(o.value), cart) : money(cart * Number(o.value) / 100);
  if (o.kind !== 'FLAT' && o.maxDiscount && o.maxDiscount > 0) {
    discount = Math.min(discount, o.maxDiscount);
  }
  discount = money(discount);
  return { cart, qualifies: !o.minOrder || cart >= o.minOrder, discount, pays: money(cart - discount) };
};

/** yyyy-MM-ddTHH:mm in India time for an instant (for "end now" and new offers). */
export const indiaMinute = (date: Date): string => {
  const india = new Date(date.getTime() + 5.5 * 60 * 60 * 1000);
  return india.toISOString().slice(0, 16);
};

/** Uses so far, against the total limit when there is one. */
export const usesLabel = (o: Offer): string =>
  o.totalLimit ? `${o.usedCount || 0} / ${o.totalLimit}` : String(o.usedCount || 0);
