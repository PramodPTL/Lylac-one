// Pure helpers for the reviews screens (storefront plan R4, §13). No Angular here, so the rules are
// tested on their own.

export type ReviewKind = 'store' | 'product';
export type ReviewStatus = 'PUBLISHED' | 'REPORTED' | 'HIDDEN';

export interface StaffReview {
  id: number;
  kind: ReviewKind;
  rating: number;
  text?: string | null;
  firstName?: string | null;
  orderId: number;
  productName?: string | null;
  status: ReviewStatus;
  reply?: string | null;
  repliedAt?: string | null;
  createdAt?: string | null;
  edited?: boolean;
  reports?: number;
  storeCode?: string | null;
};

export const MAX_REPLY = 1000;
export const MAX_REASON = 300;

/** The five stars as text, for a screen reader and a table cell alike: "4 of 5". */
export const starsLabel = (rating: number): string => {
  const r = Math.max(0, Math.min(5, Math.round(rating || 0)));
  return `${'★'.repeat(r)}${'☆'.repeat(5 - r)}`;
};

/** The translation key for a review's status. */
export const statusKey = (status: ReviewStatus): string => `REVIEWS.STATUS_${status}`;

/** What is wrong with a reply, as a translation key, or null. */
export const replyProblem = (text: string | null | undefined): string | null => {
  const value = (text || '').trim();
  if (!value) {
    return 'REVIEWS.REPLY_EMPTY';
  }
  if (value.length > MAX_REPLY) {
    return 'REVIEWS.REPLY_TOO_LONG';
  }
  return null;
};

/** What is wrong with a report's or a decision's reason, as a translation key, or null. */
export const reasonProblem = (text: string | null | undefined): string | null => {
  const value = (text || '').trim();
  if (!value) {
    return 'REVIEWS.REASON_EMPTY';
  }
  if (value.length > MAX_REASON) {
    return 'REVIEWS.REASON_TOO_LONG';
  }
  return null;
};

/** Who and what a review is about, in one line: "Asha, order 5012" or "Asha, order 5012, ORS sachets". */
export const reviewSource = (review: StaffReview): string => {
  const who = review.firstName || '-';
  const what = review.kind === 'product' && review.productName ? `, ${review.productName}` : '';
  return `${who}, #${review.orderId}${what}`;
};
