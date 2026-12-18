"use client";

import { useQueries } from "@tanstack/react-query";
import { getProduct, type NormalizedProduct } from "@/modules/medicine/services/medicine.service";
import type { SavedRef } from "../lib/savedItems";

export type SavedProduct = NormalizedProduct & { storeCode: string | null };

/**
 * Loads saved products from the backend, in the list's order (plan module 7.2). A product the
 * store no longer sells (404) is listed in `missing`, so the screen can say so and drop it.
 */
export function useSavedProducts(refs: SavedRef[]) {
  const results = useQueries({
    queries: refs.map((ref) => ({
      queryKey: ["saved-product", String(ref.id), ref.storeCode],
      queryFn: () => getProduct(ref.id, ref.storeCode ?? undefined),
      staleTime: 60_000,
      retry: (count: number, error: unknown) =>
        (error as { status?: number })?.status !== 404 && count < 2,
    })),
  });
  const products: SavedProduct[] = [];
  const missing: SavedRef[] = [];
  results.forEach((result, i) => {
    if (result.data) products.push({ ...result.data, storeCode: refs[i].storeCode });
    else if (result.isError && (result.error as { status?: number })?.status === 404) missing.push(refs[i]);
  });
  return {
    products,
    missing,
    loading: results.some((r) => r.isPending),
    failed: results.some((r) => r.isError && (r.error as { status?: number })?.status !== 404),
    retry: () => results.forEach((r) => r.isError && r.refetch()),
  };
}
