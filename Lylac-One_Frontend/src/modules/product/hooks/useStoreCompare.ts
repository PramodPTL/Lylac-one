"use client";

import { toast } from "sonner";
import { usePersistedState } from "@/shared/hooks/usePersistedState";
import { COMPARE_KEY, COMPARE_MAX, readRefs, sameProduct, type ProductId } from "@/modules/saved/lib/savedItems";
import { addToStoreCompare, removeFromCompare, startComparison, storeEntries } from "../lib/compare";

/** This store's comparison list on the device (customer frontend 5.1, D17). */
export function useStoreCompare(storeCode: string) {
  const [saved, setSaved] = usePersistedState<unknown>(COMPARE_KEY, []);
  const entries = storeEntries(readRefs(saved), storeCode);
  const has = (id: ProductId) => entries.some((ref) => sameProduct(ref.id, id));

  const add = (id: ProductId) => {
    const { outcome } = addToStoreCompare(readRefs(saved), id, storeCode);
    if (outcome === "already") return;
    if (outcome === "full") {
      toast.error(`You can compare up to ${COMPARE_MAX} products`);
      return;
    }
    if (outcome === "other-store") {
      toast("Your comparison holds products from another pharmacy.", {
        action: { label: "Start a new one", onClick: () => setSaved(startComparison(id, storeCode)) },
      });
      return;
    }
    setSaved((current: unknown) => addToStoreCompare(readRefs(current), id, storeCode).refs);
    toast.success("Added to compare");
  };
  const remove = (id: ProductId) => setSaved((current: unknown) => removeFromCompare(readRefs(current), id, storeCode));
  const toggle = (id: ProductId) => (has(id) ? remove(id) : add(id));
  return { entries, has, add, remove, toggle };
}
