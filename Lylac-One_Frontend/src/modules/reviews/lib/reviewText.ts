import type { ReadableReviewSummary } from "@/types/api";

export const MAX_TEXT = 1000;
export const MAX_REASON = 300;

/** The server's refusal codes (storefront plan §9.3) in plain words; unknown codes use the server's message. */
const REFUSALS: Record<string, string> = {
  REVIEW_NOT_DELIVERED: "You can review this order once it has been delivered.",
  REVIEW_EXISTS: "You have already reviewed this.",
  REVIEW_EDIT_CLOSED: "A review can be changed for 30 days after it was written. You can still delete it.",
  REVIEW_PRESCRIPTION: "Prescription and scheduled medicines are not reviewed, so a review never shows what someone is treated for.",
  REVIEW_NOT_IN_ORDER: "This product is not in that order.",
  REVIEW_RATING: "Choose from 1 to 5 stars.",
  REVIEW_TEXT_LINK: "Please leave out web addresses.",
  REVIEW_TEXT_EMAIL: "Please leave out e-mail addresses.",
  REVIEW_TEXT_PHONE: "Please leave out phone numbers.",
  REVIEW_TEXT_TOO_LONG: "A review can be up to 1,000 characters.",
  REVIEW_DAILY_LIMIT: "You have written 10 reviews today. Please try again tomorrow.",
  REASON_EMPTY: "Please say why you are reporting this review.",
  REASON_TOO_LONG: "A reason can be up to 300 characters.",
};

/** Words for a refused review call: the plain sentence for a known code, else the server's message. */
export function reviewProblem(error: unknown): string {
  const data = typeof error === "object" && error !== null ? (error as { data?: unknown }).data : null;
  const record = data && typeof data === "object" ? (data as { errorCode?: unknown; message?: unknown }) : {};
  const code = typeof record.errorCode === "string" ? record.errorCode : "";
  if (REFUSALS[code]) return REFUSALS[code];
  return typeof record.message === "string" && record.message ? record.message : "That did not work. Please try again.";
}

/** What is wrong with a review before it is sent, or null. The server checks links, e-mails and phones. */
export function draftProblem(rating: number, text: string): string | null {
  if (!Number.isInteger(rating) || rating < 1 || rating > 5) return REFUSALS.REVIEW_RATING;
  if (text.trim().length > MAX_TEXT) return REFUSALS.REVIEW_TEXT_TOO_LONG;
  return null;
}

/** "2026-11" as "November 2026". */
export function monthLabel(month: string | null | undefined): string {
  const match = /^(\d{4})-(\d{2})$/.exec(month || "");
  if (!match) return "";
  const date = new Date(Date.UTC(Number(match[1]), Number(match[2]) - 1, 1));
  return date.toLocaleDateString("en-IN", { month: "long", year: "numeric", timeZone: "UTC" });
}

/** The rating line under a pharmacy's name: the average only from 3 reviews (§8.9). */
export function summaryLine(summary: ReadableReviewSummary): string {
  if (!summary.count) return "No reviews yet";
  const reviews = `${summary.count} ${summary.count === 1 ? "review" : "reviews"}`;
  return typeof summary.average === "number" ? `${summary.average.toFixed(1)} out of 5 from ${reviews}` : reviews;
}

/** Share of reviews that gave a star, 0 to 100, for the bar beside it. */
export function starShare(summary: ReadableReviewSummary, star: number): number {
  const count = summary.stars?.[star - 1] ?? 0;
  return summary.count ? Math.round((count / summary.count) * 100) : 0;
}
