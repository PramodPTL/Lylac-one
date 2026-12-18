"use client";
import { useCallback } from "react";
import { useRouter } from "next/navigation";
import { useLiveStore } from "@/hooks/useCatalog";
import { STORE_CODE } from "@/lib/api";
import { storePaths } from "@/lib/storeSlug";

/**
 * The marketplace's categories are the configured store's, so a category opens that store's
 * category page (plan module 7.1: it used to open an unfiltered search). Until the store has
 * loaded, the search screen opens instead.
 */
export function useOpenCategory(onFallback: () => void) {
  const router = useRouter();
  const slug = useLiveStore(STORE_CODE).data?.slug;
  return useCallback(
    (categoryId: string | number | null | undefined) => {
      if (slug && categoryId != null) router.push(storePaths.category(slug, categoryId));
      else onFallback();
    },
    [slug, router, onFallback],
  );
}
