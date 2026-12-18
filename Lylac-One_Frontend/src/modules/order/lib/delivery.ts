// Delivery or pickup at checkout (ADR 0020, plan module 8.11). Pure, so the choice and the
// amount it adds can be tested. A store without delivery settings is left as it was: no choice,
// no charge, and the order is placed for the cart total.

import type { ReadableDeliveryOption, ReadableDeliveryOptions } from "@/types/api";

export interface DeliveryPick {
  /** What to send as deliveryMethod; null when the store has no delivery settings. */
  method: string | null;
  /** Added to the cart total to make the amount to pay. */
  charge: number;
  option: ReadableDeliveryOption | null;
  /** Why the store cannot take this order at all, in words for the customer. */
  problem: string | null;
}

const NOT_PRICED: DeliveryPick = { method: null, charge: 0, option: null, problem: null };

/** The customer's choice if it can be used, else delivery, else pickup. */
export function pickDelivery(options: ReadableDeliveryOptions | null | undefined, chosen?: string | null): DeliveryPick {
  if (!options?.configured) return NOT_PRICED;
  const usable = options.options.filter((option) => option.available);
  const option =
    usable.find((item) => item.method === chosen) || usable.find((item) => item.method === "DELIVERY") || usable[0];
  if (!option) {
    const reason = options.options.find((item) => item.message)?.message;
    return { method: null, charge: 0, option: null, problem: reason || "This pharmacy cannot deliver this order or have it collected." };
  }
  return { method: option.method, charge: Number(option.charge) || 0, option, problem: null };
}

/** "30 to 60 min", "about 45 min", or null when the store gives no time. */
export function deliveryTime(min?: number | null, max?: number | null): string | null {
  if (min != null && max != null && max > min) return `${min} to ${max} min`;
  const one = min ?? max;
  return one != null ? `about ${one} min` : null;
}

/** The words for one option: its name, then its price, time and free-delivery amount, or why not. */
export function deliveryOptionLabel(option: ReadableDeliveryOption): { label: string; detail: string } {
  if (option.method === "PICKUP") {
    return { label: "Collect from the pharmacy", detail: option.available ? "Free" : option.message || "Not offered" };
  }
  const label = option.zoneName ? `Delivery to ${option.zoneName}` : "Delivery";
  if (!option.available) return { label, detail: option.message || "Not available for this order" };
  const parts = [option.free ? "Free" : option.displayCharge || String(option.charge)];
  const time = deliveryTime(option.estimatedMinutesMin, option.estimatedMinutesMax);
  if (time) parts.push(time);
  if (!option.free && option.displayFreeDeliveryAbove) parts.push(`free from ${option.displayFreeDeliveryAbove}`);
  return { label, detail: parts.join(", ") };
}

export interface TotalLine {
  code: string;
  label: string;
  amount: string;
  grand: boolean;
}

/**
 * The cart's total lines with the delivery choice before the grand total, and the grand total
 * raised by the delivery charge, so the summary shows what the customer pays.
 */
export function linesWithDelivery(lines: TotalLine[], pick: DeliveryPick, cartTotal: number, money: (value: number) => string): TotalLine[] {
  if (!pick.method) return lines;
  const charged = pick.charge > 0;
  const line: TotalLine = {
    code: "delivery",
    label: pick.method === "PICKUP" ? "Pickup" : "Delivery",
    amount: charged ? pick.option?.displayCharge || money(pick.charge) : "Free",
    grand: false,
  };
  const grand = lines.filter((item) => item.grand).map((item) => (charged ? { ...item, amount: money(cartTotal + pick.charge) } : item));
  return [...lines.filter((item) => !item.grand && item.code !== "order.total.shipping"), line, ...grand];
}
