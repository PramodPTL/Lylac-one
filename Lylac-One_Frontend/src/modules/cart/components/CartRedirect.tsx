"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { useQuery } from "@tanstack/react-query";
import { storePaths } from "@/lib/storeSlug";
import { getStore } from "@/modules/store/services/store.service";
import { useCart } from "../hooks/useCart";

// The cart and checkout live on the store's pages (plan modules 5.2 and 5.3). The old
// /?view=cart and /?view=checkout screens send the shopper to the store the cart belongs to.
export function CartRedirect({ to, onBrowse }: { to: "cart" | "checkout"; onBrowse: () => void }) {
  const router = useRouter();
  const state = useCart();
  const storeCode = state.lines.length > 0 ? state.store?.code ?? null : null;
  const knownSlug = state.store?.slug || null;
  const lookup = useQuery({
    queryKey: ["cart-store", storeCode],
    queryFn: () => getStore(storeCode!),
    enabled: !!storeCode && !knownSlug,
    staleTime: 5 * 60_000,
  });
  const slug = knownSlug || lookup.data?.slug || null;

  useEffect(() => {
    if (storeCode && slug) router.replace(storePaths[to](slug));
  }, [router, storeCode, slug, to]);

  const empty = state.ready && !storeCode;
  const failed = !!storeCode && !knownSlug && (lookup.isError || (lookup.isSuccess && !lookup.data));
  return (
    <div className="container py-16 text-center max-w-md mx-auto" role="status" aria-live="polite">
      {empty || failed ? (
        <>
          <h1 className="text-2xl font-bold">{empty ? "Your cart is empty" : "We could not open your cart"}</h1>
          <p className="text-muted-foreground mt-2">
            {empty
              ? "Open a pharmacy and add the items you need."
              : "The pharmacy your cart belongs to could not be loaded. Please try again."}
          </p>
          <button onClick={onBrowse} className="mt-6 text-sm text-primary font-semibold">
            Browse pharmacies
          </button>
        </>
      ) : (
        <div className="w-8 h-8 mx-auto border-2 border-primary border-t-transparent rounded-full animate-spin" />
      )}
    </div>
  );
}
