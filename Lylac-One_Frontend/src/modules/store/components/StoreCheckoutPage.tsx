"use client";

import { storePaths } from "@/lib/storeSlug";
import { SharedCheckoutPage } from "@/modules/cart/components/SharedCheckoutPage";
import { useStoreShell } from "./StoreShell";
import { useEffect } from "react";
import { track } from "@/modules/analytics/lib/events";

// Checkout in the store's colours (plan modules 5.3 and 6.3): one order per pharmacy in the cart.
export function StoreCheckoutPage() {
  const { store, theme } = useStoreShell();
  useEffect(() => {
    track(store.code, "CHECKOUT_STARTED");
  }, [store.code]);
  return (
    <SharedCheckoutPage theme={theme} cartHref={storePaths.cart(store.slug)} continueHref={storePaths.home(store.slug)} />
  );
}
