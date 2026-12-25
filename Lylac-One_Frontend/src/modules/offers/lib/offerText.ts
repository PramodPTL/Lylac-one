import { formatMoney } from "@/modules/cart/lib/cartEngine";
import type { ReadableCartOffer, ReadablePublicOffer } from "@/types/api";

/** "10% off" or "₹50 off". */
export function offerValue(offer: Pick<ReadablePublicOffer, "kind" | "value">, currency?: string | null): string {
  return offer.kind === "FLAT" ? `${formatMoney(offer.value, currency || "INR")} off` : `${Number(offer.value)}% off`;
}

/** The conditions under the headline: minimum order, maximum discount, sign-in. */
export function offerConditions(offer: ReadablePublicOffer, currency?: string | null): string[] {
  const out: string[] = [];
  if (offer.minOrder && offer.minOrder > 0) out.push(`On orders of ${formatMoney(offer.minOrder, currency || "INR")} or more`);
  if (offer.kind === "PERCENT" && offer.maxDiscount && offer.maxDiscount > 0) {
    out.push(`Up to ${formatMoney(offer.maxDiscount, currency || "INR")} off`);
  }
  if (offer.signInRequired) out.push("Sign in to use it");
  return out;
}

const MONTHS = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"];

/** "Ends 31 Jan 2027, 11:59 PM" from the API's India-time minute; empty when unreadable. */
export function offerEnds(endsAt: string | null | undefined): string {
  const m = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/.exec(endsAt || "");
  if (!m) return "";
  const hour = Number(m[4]);
  const h12 = hour % 12 === 0 ? 12 : hour % 12;
  return `Ends ${Number(m[3])} ${MONTHS[Number(m[2]) - 1]} ${m[1]}, ${h12}:${m[5]} ${hour < 12 ? "AM" : "PM"}`;
}

export const NOT_ON_PRESCRIPTION = "Not valid on prescription medicines.";

/** What to tell the shopper about a code that gives nothing now, from the server's reason. */
export function offerProblem(offer: Pick<ReadableCartOffer, "errorCode" | "message" | "amountToUnlock">, currency?: string | null): string {
  switch (offer.errorCode) {
    case "OFFER_MIN_ORDER":
      return offer.amountToUnlock && offer.amountToUnlock > 0
        ? `Add ${formatMoney(offer.amountToUnlock, currency || "INR")} more to use this offer.`
        : offer.message || "Your cart is below this offer's minimum order.";
    case "OFFER_SIGN_IN":
      return "Sign in to use this offer.";
    case "OFFER_NO_ELIGIBLE_ITEMS":
      return `No item in your cart can take this offer. ${NOT_ON_PRESCRIPTION}`;
    case "OFFER_ENDED":
      return "This offer has ended.";
    case "OFFER_USED_UP":
      return "This offer has been used up.";
    case "OFFER_CUSTOMER_LIMIT":
      return "You have already used this offer.";
    case "OFFER_NOT_FOUND":
      return "This code is not valid at this pharmacy.";
    default:
      return offer.message || "This code cannot be used.";
  }
}

/** The error code an API error carries in its body, if any. */
export function errorCodeOf(error: unknown): string | null {
  const data = typeof error === "object" && error !== null ? (error as { data?: unknown }).data : null;
  const code = data && typeof data === "object" ? (data as { errorCode?: unknown }).errorCode : null;
  return typeof code === "string" ? code : null;
}

/** True when an API error is an offer refusal (a code that stopped working, or no use left). */
export function isOfferRefusal(error: unknown): boolean {
  return /^OFFER_/.test(errorCodeOf(error) || "");
}
