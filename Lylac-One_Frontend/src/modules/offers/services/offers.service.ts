import api from "@/lib/api";
import type { ReadablePublicOffer, ReadableShoppingCart, StorefrontFeatures } from "@/types/api";

export const ALL_OFF: StorefrontFeatures = { offers: false, reviews: false, articles: false, analytics: false };

/** Only a literal true counts as on: an unreadable answer leaves every feature off (ADR 0044). */
export function toFeatures(raw: unknown): StorefrontFeatures {
  const value = (raw && typeof raw === "object" ? raw : {}) as Record<string, unknown>;
  return {
    offers: value.offers === true,
    reviews: value.reviews === true,
    articles: value.articles === true,
    analytics: value.analytics === true,
  };
}

// GET /api/v1/storefront/features
export async function getStorefrontFeatures(): Promise<StorefrontFeatures> {
  try {
    const { data } = await api.get<StorefrontFeatures>("/api/v1/storefront/features");
    return toFeatures(data);
  } catch {
    return ALL_OFF;
  }
}

// GET /api/v1/store/offers?store=: live offers only (404 while offers are off).
export async function listStoreOffers(store: string): Promise<ReadablePublicOffer[]> {
  const { data } = await api.get<ReadablePublicOffer[]>("/api/v1/store/offers", { params: { store } });
  return Array.isArray(data) ? data : [];
}

// DELETE /api/v1/cart/{code}/promo and /api/v1/auth/cart/{code}/promo
export async function removePromo({ base, code, store }: { base: string; code: string; store: string }): Promise<ReadableShoppingCart | null> {
  const { data } = await api.delete<ReadableShoppingCart>(`${base}/${encodeURIComponent(code)}/promo`, { params: { store } });
  return data || null;
}
