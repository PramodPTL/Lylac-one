import { formatMoney } from "@/modules/cart/lib/cartEngine";
import type { ReadableCartOffer, ReadablePublicOffer } from "@/types/api";
import { type Translate, english, msg } from "@/i18n/translate";

/** "10% off" or "₹50 off". */
export function offerValue(offer: Pick<ReadablePublicOffer, "kind" | "value">, currency?: string | null, t: Translate = english): string {
  return offer.kind === "FLAT"
    ? t("{amount} off", { amount: formatMoney(offer.value, currency || "INR") })
    : t("{discount}% off", { discount: Number(offer.value) });
}

/** The conditions under the headline: minimum order, maximum discount, sign-in. */
export function offerConditions(offer: ReadablePublicOffer, currency?: string | null, t: Translate = english): string[] {
  const out: string[] = [];
  if (offer.minOrder && offer.minOrder > 0) out.push(t("On orders of {amount} or more", { amount: formatMoney(offer.minOrder, currency || "INR") }));
  if (offer.kind === "PERCENT" && offer.maxDiscount && offer.maxDiscount > 0) {
    out.push(t("Up to {amount} off", { amount: formatMoney(offer.maxDiscount, currency || "INR") }));
  }
  if (offer.signInRequired) out.push(t("Sign in to use it"));
  return out;
}

const MONTHS = [
  msg("Jan"), msg("Feb"), msg("Mar"), msg("Apr"), msg("May"), msg("Jun"),
  msg("Jul"), msg("Aug"), msg("Sep"), msg("Oct"), msg("Nov"), msg("Dec"),
];

/** "Ends 31 Jan 2027, 11:59 PM" from the API's India-time minute; empty when unreadable. */
export function offerEnds(endsAt: string | null | undefined, t: Translate = english): string {
  const m = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/.exec(endsAt || "");
  if (!m) return "";
  const hour = Number(m[4]);
  const h12 = hour % 12 === 0 ? 12 : hour % 12;
  return t("Ends {day} {month} {year}, {time}", {
    day: Number(m[3]),
    month: t(MONTHS[Number(m[2]) - 1]),
    year: m[1],
    time: `${h12}:${m[5]} ${hour < 12 ? "AM" : "PM"}`,
  });
}

export const NOT_ON_PRESCRIPTION = msg("Not valid on prescription medicines.");

/** What to tell the shopper about a code that gives nothing now, from the server's reason. */
export function offerProblem(
  offer: Pick<ReadableCartOffer, "errorCode" | "message" | "amountToUnlock">,
  currency?: string | null,
  t: Translate = english,
): string {
  switch (offer.errorCode) {
    case "OFFER_MIN_ORDER":
      return offer.amountToUnlock && offer.amountToUnlock > 0
        ? t("Add {amount} more to use this offer.", { amount: formatMoney(offer.amountToUnlock, currency || "INR") })
        : offer.message || t("Your cart is below this offer's minimum order.");
    case "OFFER_SIGN_IN":
      return t("Sign in to use this offer.");
    case "OFFER_NO_ELIGIBLE_ITEMS":
      return `${t("No item in your cart can take this offer.")} ${t(NOT_ON_PRESCRIPTION)}`;
    case "OFFER_ENDED":
      return t("This offer has ended.");
    case "OFFER_USED_UP":
      return t("This offer has been used up.");
    case "OFFER_CUSTOMER_LIMIT":
      return t("You have already used this offer.");
    case "OFFER_NOT_FOUND":
      return t("This code is not valid at this pharmacy.");
    default:
      return offer.message || t("This code cannot be used.");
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
