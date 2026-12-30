// Store pages live at /<store-slug> and below (ADR 0009). The rules match the backend's
// StoreSlugs: lower case, 2 to 60 letters, digits and single hyphens, and not a word the
// storefront keeps for its own pages.

// The same words as StoreSlugs.RESERVED in the backend and docs/operations/reserved-store-slugs.sql;
// storeSlug.reserved.test.ts fails when they differ. Add a word here before adding its page (ADR 0055).
export const RESERVED_STORE_SLUGS: ReadonlySet<string> = new Set([
  "account", "api", "auth", "cart", "checkout", "health", "help", "login", "logout", "orders",
  "register", "search", "store", "stores", "_next", "static", "admin", "customer",
  // Lylac-One's own pages (brand site plan)
  "about", "categories", "contact", "for-pharmacies", "how-it-works", "legal", "medicines",
  "pharmacies", "stories", "trust", "updates",
  // kept free for later pages
  "app", "blog", "careers", "demo", "faq", "features", "health-concerns", "offers", "partners",
  "pharmacy", "press", "pricing", "privacy", "security", "status", "support", "terms",
]);

const SLUG_SHAPE = /^[a-z0-9]+(-[a-z0-9]+)*$/;

/** The slug as it appears in a URL segment, decoded, trimmed and lower-cased. */
export function normalizeStoreSlug(segment: string | null | undefined): string {
  let value = segment || "";
  try {
    value = decodeURIComponent(value);
  } catch {
    // keep the raw segment; it fails the shape check below
  }
  return value.trim().toLowerCase();
}

/** True when the slug could belong to a store; false means no lookup is needed. */
export function isStoreSlug(slug: string): boolean {
  return slug.length >= 2 && slug.length <= 60 && SLUG_SHAPE.test(slug) && !RESERVED_STORE_SLUGS.has(slug);
}

const seg = (value: string | number) => encodeURIComponent(String(value));

export const storePaths = {
  home: (slug: string) => `/${seg(slug)}`,
  section: (slug: string, id: string) => `/${seg(slug)}#${seg(id)}`,
  product: (slug: string, product: string | number) => `/${seg(slug)}/product/${seg(product)}`,
  category: (slug: string, categoryId: string | number, page = 1) =>
    `/${seg(slug)}/category/${seg(categoryId)}${page > 1 ? `?page=${page}` : ""}`,
  cart: (slug: string) => `/${seg(slug)}/cart`,
  compare: (slug: string) => `/${seg(slug)}/compare`,
  about: (slug: string) => `/${seg(slug)}/about`,
  /** The store's live offer codes with full terms (storefront plan R3). */
  offers: (slug: string) => `/${seg(slug)}/offers`,
  /** Every category of the store, as a tree with counts (storefront plan R1). */
  categories: (slug: string) => `/${seg(slug)}/categories`,
  /** Lylac-One's health articles inside the store's pages; their canonical address is /health (storefront plan R5). */
  articles: (slug: string) => `/${seg(slug)}/articles`,
  article: (slug: string, articleSlug: string) => `/${seg(slug)}/articles/${seg(articleSlug)}`,
  checkout: (slug: string) => `/${seg(slug)}/checkout`,
  search: (slug: string, query = "") =>
    `/${seg(slug)}/search${query.trim() ? `?q=${encodeURIComponent(query.trim())}` : ""}`,
};

// A product's link segment: its friendly URL, or product-<id> when it has none
// (normalizeProduct gives that form), which productKey reads back as the id.
export function productSegment(medicine: { id?: string | number | null; slug?: string | null }): string {
  return medicine.slug || `product-${medicine.id}`;
}

// What to ask the product API for: the id for product-<id>, otherwise the friendly URL.
export function productKey(segment: string): string {
  let value = segment;
  try {
    value = decodeURIComponent(segment);
  } catch {
    // keep the raw segment
  }
  const byId = /^product-(\d+)$/.exec(value.trim());
  return byId ? byId[1] : value.trim();
}
