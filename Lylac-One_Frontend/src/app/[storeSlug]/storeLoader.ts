import { cache } from "react";
import { headers } from "next/headers";
import { getStoreBySlug } from "@/modules/store/services/store.service";
import { getCategory, getProduct } from "@/modules/medicine/services/medicine.service";
import { siteOrigin } from "@/lib/sitemap";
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

// A category of that store for a category page's metadata; another store's or a missing one is null.
export const loadStoreCategory = cache(async (storeCode: string, id: number) => {
  try {
    return await getCategory(id, storeCode);
  } catch (error) {
    if (isApiError(error) && error.status === 404) return null;
    throw error;
  }
});

/** This site's origin for absolute addresses: NEXT_PUBLIC_SITE_URL, else the request's host. */
export async function requestOrigin(): Promise<string> {
  const requestHeaders = await headers();
  const host = requestHeaders.get("x-forwarded-host") || requestHeaders.get("host") || "localhost";
  const proto = requestHeaders.get("x-forwarded-proto") || "http";
  return siteOrigin(`${proto}://${host}`);
}

export type StoreRouteParams = { params: Promise<{ storeSlug: string }> };
