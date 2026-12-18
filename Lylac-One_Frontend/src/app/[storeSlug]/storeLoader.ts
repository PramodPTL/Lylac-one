import { cache } from "react";
import { getStoreBySlug } from "@/modules/store/services/store.service";
import { getProduct } from "@/modules/medicine/services/medicine.service";
import { isApiError } from "@/lib/api";
import { productKey } from "@/lib/storeSlug";

// Loads the store a /<slug> address names (plan module 4.1), once per request: the layout,
// its metadata and the pages under it share the result. Unknown slugs give null (a 404);
// backend and network errors are not swallowed and reach error.tsx.
export const loadStoreBySlug = cache(async (slug: string) => getStoreBySlug(slug));

// The product for a product page's metadata, in that store's catalogue.
export const loadStoreProduct = cache(async (storeCode: string, segment: string) => {
  try {
    return await getProduct(productKey(segment), storeCode);
  } catch (error) {
    if (isApiError(error) && error.status === 404) return null;
    throw error;
  }
});

export type StoreRouteParams = { params: Promise<{ storeSlug: string }> };
