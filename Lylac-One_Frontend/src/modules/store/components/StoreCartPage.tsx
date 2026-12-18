"use client";

import { storePaths } from "@/lib/storeSlug";
import { SharedCartPage } from "@/modules/cart/components/SharedCartPage";
import { useStoreShell } from "./StoreShell";

// The shared cart in the store's colours (plan modules 5.2 and 6.4): every pharmacy's items,
// grouped by pharmacy.
export function StoreCartPage() {
  const { store, theme } = useStoreShell();
  return (
    <SharedCartPage
      theme={theme}
      continueHref={storePaths.home(store.slug)}
      checkoutHref={storePaths.checkout(store.slug)}
    />
  );
}
