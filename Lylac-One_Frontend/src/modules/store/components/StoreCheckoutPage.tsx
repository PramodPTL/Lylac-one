"use client";

import { storePaths } from "@/lib/storeSlug";
import { SharedCheckoutPage } from "@/modules/cart/components/SharedCheckoutPage";
import { useStoreShell } from "./StoreShell";

// Checkout in the store's colours (plan modules 5.3 and 6.3): one order per pharmacy in the cart.
export function StoreCheckoutPage() {
  const { store, theme } = useStoreShell();
  return (
    <SharedCheckoutPage theme={theme} cartHref={storePaths.cart(store.slug)} continueHref={storePaths.home(store.slug)} />
  );
}
