import type { ReadableReviewSummary } from "@/types/api";
import { type Translate, english, msg } from "@/i18n/translate";

export const MAX_TEXT = 1000;
export const MAX_REASON = 300;

/** The server's refusal codes (storefront plan §9.3) in plain words; unknown codes use the server's message. */
const REFUSALS: Record<string, string> = {
  REVIEW_NOT_DELIVERED: msg("You can review this order once it has been delivered."),
  REVIEW_EXISTS: msg("You have already reviewed this."),
  REVIEW_EDIT_CLOSED: msg("A review can be changed for 30 days after it was written. You can still delete it."),
  REVIEW_PRESCRIPTION: msg("Prescription and scheduled medicines are not reviewed, so a review never shows what someone is treated for."),
  REVIEW_NOT_IN_ORDER: msg("This product is not in that order."),
  REVIEW_RATING: msg("Choose from 1 to 5 stars."),
  REVIEW_TEXT_LINK: msg("Please leave out web addresses."),
  REVIEW_TEXT_EMAIL: msg("Please leave out e-mail addresses."),
  REVIEW_TEXT_PHONE: msg("Please leave out phone numbers."),
  REVIEW_TEXT_TOO_LONG: msg("A review can be up to 1,000 characters."),
  REVIEW_DAILY_LIMIT: msg("You have written 10 reviews today. Please try again tomorrow."),
  REASON_EMPTY: msg("Please say why you are reporting this review."),
  REASON_TOO_LONG: msg("A reason can be up to 300 characters."),
};

/** Words for a refused review call: the plain sentence for a known code, else the server's message. */
export function reviewProblem(error: unknown): string {
  const data = typeof error === "object" && error !== null ? (error as { data?: unknown }).data : null;
  const record = data && typeof data === "object" ? (data as { errorCode?: unknown; message?: unknown }) : {};
  const code = typeof record.errorCode === "string" ? record.errorCode : "";
  if (REFUSALS[code]) return REFUSALS[code];
  return typeof record.message === "string" && record.message ? record.message : msg("That did not work. Please try again.");
}

/** What is wrong with a review before it is sent, or null. The server checks links, e-mails and phones. */
export function draftProblem(rating: number, text: string): string | null {
  if (!Number.isInteger(rating) || rating < 1 || rating > 5) return REFUSALS.REVIEW_RATING;
  if (text.trim().length > MAX_TEXT) return REFUSALS.REVIEW_TEXT_TOO_LONG;
  return null;
}

/** "2026-11" as "November 2026". */
export function monthLabel(month: string | null | undefined, t: Translate = english): string {
  const match = /^(\d{4})-(\d{2})$/.exec(month || "");
  if (!match) return "";
  const date = new Date(Date.UTC(Number(match[1]), Number(match[2]) - 1, 1));
  return date.toLocaleDateString(t.locale, { month: "long", year: "numeric", timeZone: "UTC" });
}

/** The rating line under a pharmacy's name: the average only from 3 reviews (§8.9). */
export function summaryLine(summary: ReadableReviewSummary, t: Translate = english): string {
  if (!summary.count) return t("No reviews yet");
  const reviews = t(summary.count === 1 ? "{count} review" : "{count} reviews", { count: summary.count });
  return typeof summary.average === "number" ? t("{average} out of 5 from {reviews}", { average: summary.average.toFixed(1), reviews }) : reviews;
}

/** Share of reviews that gave a star, 0 to 100, for the bar beside it. */
export function starShare(summary: ReadableReviewSummary, star: number): number {
  const count = summary.stars?.[star - 1] ?? 0;
  return summary.count ? Math.round((count / summary.count) * 100) : 0;
}
