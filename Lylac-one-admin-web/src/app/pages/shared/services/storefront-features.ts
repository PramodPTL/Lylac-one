/** Features that wait for outside approval (ADR 0044). Each is off unless the server says on. */
export interface StorefrontFeatures {
  offers: boolean;
  reviews: boolean;
  articles: boolean;
  analytics: boolean;
}

export const ALL_OFF: StorefrontFeatures = { offers: false, reviews: false, articles: false, analytics: false };

/** Reads GET /v1/storefront/features once; anything unreadable counts as off. */
export const toFeatures = (raw: any): StorefrontFeatures => ({
  offers: raw?.offers === true,
  reviews: raw?.reviews === true,
  articles: raw?.articles === true,
  analytics: raw?.analytics === true,
});
