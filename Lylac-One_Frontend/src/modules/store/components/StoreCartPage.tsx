"use client";

import { useQuery } from "@tanstack/react-query";
import { storePaths } from "@/lib/storeSlug";
import { SharedCartPage } from "@/modules/cart/components/SharedCartPage";
import { listFeatured } from "@/modules/medicine/services/medicine.service";
import { BuyAgainRow } from "./BuyAgainRow";
import { RecentlyViewed } from "./StoreHomeSections";
import { useStoreShell } from "./StoreShell";
import { StoreProductGrid } from "./StoreProductGrid";
import { useT } from "@/i18n/LanguageProvider";

// The shared cart in the store's colours (plan modules 5.2 and 6.4): every pharmacy's items,
// grouped by pharmacy. An empty cart offers this store's own products only (storefront plan §8.7).
export function StoreCartPage() {
  const { store, theme, details } = useStoreShell();
  return (
    <SharedCartPage
      theme={theme}
      continueHref={storePaths.home(store.slug)}
      checkoutHref={storePaths.checkout(store.slug)}
      freeDelivery={
        typeof details.freeDeliveryAbove === "number" ? { storeCode: store.code, above: details.freeDeliveryAbove } : undefined
      }
      emptyExtras={
        <>
          <BuyAgainRow limit={4} />
          <RecentlyViewed limit={4} />
          <FeaturedRow />
        </>
      }
    />
  );
}

/** The store's featured products, promotable only (S1); hidden when it has none. */
function FeaturedRow() {
  const t = useT();
  const { store } = useStoreShell();
  const featured = useQuery({
    queryKey: ["cart-featured", store.code],
    queryFn: () => listFeatured(store.code),
    staleTime: 5 * 60_000,
  });
  const items = (featured.data || []).slice(0, 4);
  if (!items.length) return null;
  return (
    <section className="mt-12" aria-labelledby="cart-featured">
      <h2 id="cart-featured" className="text-xl md:text-2xl font-extrabold tracking-tight mb-4">
        {t("Featured at {name}", { name: store.name })}
      </h2>
      <StoreProductGrid items={items} />
    </section>
  );
}
