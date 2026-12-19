// Records what a customer did at a shop: on the account when signed in, else on this device
// (ADR 0025). It never throws and nothing waits for it. Orders of signed-in customers are
// recorded by the backend.
import { sessionStore, STORE_CODE } from "@/lib/api";
import { viewingStore } from "@/lib/storeContext";
import { refreshDelayAt } from "@/modules/auth/session";
import { trackInteraction } from "../services/shopHistory.service";
import { record } from "./guestHistory";

const signedIn = () =>
  Boolean(sessionStore.current()) && refreshDelayAt(sessionStore.expires(), Date.now()) !== null;

export function trackShopInteraction(storeCode: string | null | undefined, type: "PRODUCT_VIEW" | "ADD_TO_CART"): void {
  if (!storeCode || typeof window === "undefined") return;
  try {
    if (signedIn()) void trackInteraction(storeCode, type).catch(() => undefined);
    else record(storeCode, type);
  } catch {
    // Tracking must not break the page.
  }
}

/** A placed order, kept on the device for a guest only. */
export function recordGuestOrder(isAuthed: boolean, storeCode: string): void {
  if (isAuthed) return;
  try {
    record(storeCode, "ORDER_PLACED");
  } catch {
    // The order is placed; history must not report it as failed.
  }
}

/** The shop whose product is on screen. Browser only: the viewed store is kept per tab. */
export function viewedStoreCode(productStore?: string | null, screenStore?: string | null): string {
  return productStore ?? screenStore ?? viewingStore.get() ?? STORE_CODE;
}
