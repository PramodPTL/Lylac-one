"use client";
import { useCallback } from "react";
import { useRouter } from "next/navigation";
import { useQueryClient } from "@tanstack/react-query";
import { storeApi } from "@/services";
import { STORE_CODE } from "@/lib/api";
import { storePaths } from "@/lib/storeSlug";

/**
 * The marketplace's categories are the configured store's, so a category opens that store's
 * category page (plan module 7.1: it used to open an unfiltered search). The store's address is
 * asked for only when a category is opened; without one, the search screen opens instead.
 */
export function useOpenCategory(onFallback: () => void) {
  const router = useRouter();
  const queryClient = useQueryClient();
  return useCallback(
    async (categoryId: string | number | null | undefined) => {
      if (categoryId == null) return onFallback();
      const store = await queryClient
        .fetchQuery({ queryKey: ["store", STORE_CODE], queryFn: () => storeApi.getStore(STORE_CODE) })
        .catch(() => null);
      if (store?.slug) router.push(storePaths.category(store.slug, categoryId));
      else onFallback();
    },
    [queryClient, router, onFallback],
  );
}
