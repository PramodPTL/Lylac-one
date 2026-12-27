// Checking out the shared cart (plan module 6.3, ADR 0018): one order per pharmacy, placed one
// after the other with that store's own checkout. An order that fails does not undo the ones
// already placed (payment is offline, so nothing was charged); the result says which is which.

import type { CartStoreRef } from "@/modules/cart/lib/cartEngine";
import { type Translate, english, msg } from "@/i18n/translate";

export interface StoreOrderResult {
  store: CartStoreRef;
  ok: boolean;
  orderId?: number;
  total?: string | null;
  method?: string;
  error?: string;
}

export interface SplitCheckoutInput<T extends { store: CartStoreRef }> {
  carts: T[];
  /** Places one store's order and returns its id, total and how the customer pays. */
  place: (cart: T) => Promise<{ orderId: number; total?: string | null; method: string }>;
  /** Runs once before the first order, e.g. saving a signed-in customer's address. */
  before?: () => Promise<void>;
  onProgress?: (result: StoreOrderResult) => void;
  describeError?: (error: unknown) => string;
}

export async function placeStoreOrders<T extends { store: CartStoreRef }>({
  carts,
  place,
  before,
  onProgress,
  describeError = (error) => (error instanceof Error ? error.message : msg("The order could not be placed.")),
}: SplitCheckoutInput<T>): Promise<StoreOrderResult[]> {
  if (before) await before();
  const results: StoreOrderResult[] = [];
  for (const cart of carts) {
    let result: StoreOrderResult;
    try {
      const placed = await place(cart);
      result = { store: cart.store, ok: true, orderId: placed.orderId, total: placed.total ?? null, method: placed.method };
    } catch (error) {
      result = { store: cart.store, ok: false, error: describeError(error) };
    }
    results.push(result);
    onProgress?.(result);
  }
  return results;
}

/** One line for the confirmation: how many orders were placed and how many failed. */
export function checkoutSummary(results: StoreOrderResult[], t: Translate = english): string {
  const placed = results.filter((result) => result.ok).length;
  const failed = results.length - placed;
  if (results.length === 0) return t("Nothing was ordered.");
  if (failed === 0) return t(placed === 1 ? "Your order is placed." : "Your {placed} orders are placed.", { placed });
  if (placed === 0) return t(failed === 1 ? "Your order could not be placed." : "None of your orders could be placed.");
  return t("{placed} of {count} orders are placed. The rest are still in your cart.", { placed, count: results.length });
}

/** The backend answers 400 when an order asks for more than the store's stock (plan module 6.3). */
export const NOT_ENOUGH_STOCK =
  msg("Not enough stock for an item in this pharmacy's cart. Please lower the quantity and try again.");

/** What to show for one store's failed order. */
export function orderErrorMessage(error: unknown, fallback = msg("The order could not be placed.")): string {
  const e = (typeof error === "object" && error !== null ? error : {}) as { status?: number; message?: unknown };
  const message = typeof e.message === "string" ? e.message.trim() : "";
  if (e.status === 400 && (!message || /^Request failed/i.test(message) || /stock/i.test(message))) {
    return NOT_ENOUGH_STOCK;
  }
  return message && !/^Request failed/i.test(message) ? message : fallback;
}
