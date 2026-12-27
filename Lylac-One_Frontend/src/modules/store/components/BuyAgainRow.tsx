"use client";

import { useQuery } from "@tanstack/react-query";
import { useAuth } from "@/modules/auth/AuthProvider";
import { getFrequentProducts } from "@/modules/medicine/services/medicine.service";
import { useStoreShell } from "./StoreShell";
import { StoreProductGrid } from "./StoreProductGrid";
import { useT } from "@/i18n/LanguageProvider";

/**
 * "Buy again" (customer frontend 6.5): the signed-in customer's most ordered products at this
 * pharmacy, from their own orders here only. Hidden for guests, while loading, on error and when
 * there is nothing to show.
 */
export function BuyAgainRow({ limit = 8 }: { limit?: number } = {}) {
  const t = useT();
  const { store } = useStoreShell();
  const { isAuthed, token } = useAuth();
  const frequent = useQuery({
    queryKey: ["buy-again", store.code, token],
    queryFn: () => getFrequentProducts(store.code, Math.max(8, limit)),
    enabled: isAuthed,
    staleTime: 5 * 60_000,
  });
  const items = (frequent.data || []).map((item) => item.product).slice(0, limit);
  if (!isAuthed || !items.length) return null;
  return (
    <section className="container mt-10" aria-labelledby="buy-again">
      <h2 id="buy-again" className="text-xl font-bold mb-4">
        {t("Buy again at {name}", { name: store.name })}
      </h2>
      <StoreProductGrid items={items} />
    </section>
  );
}
