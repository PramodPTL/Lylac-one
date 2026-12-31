import api, { fixImageUrl } from "@/lib/api";
import type {
  ReadableCategory,
  ReadableCategoryList,
  ReadableManufacturer,
  ReadableManufacturerList,
  ReadableProduct,
  ReadableProductList,
  ReadableSoldAs,
  ReadablePublicReview,
  ValueList,
} from "@/types/api";
import { highlightPoints, plainText, specificationRows, type SpecRow } from "@/modules/product/lib/productInfo";
import { msg } from "@/i18n/translate";

// GET /api/v1/products (list)
export type ProductListParams = {
  page?: number;
  count?: number;
  store?: string | number;
  category?: string;
  manufacturer?: string;
  name?: string;
  keyword?: string;
  /** price_asc, price_desc or newest; left out keeps the store's own order. */
  sort?: "price_asc" | "price_desc" | "newest";
  /** What the shopper pays, special prices included (the API's effective price). */
  minPrice?: number;
  maxPrice?: number;
  inStock?: boolean;
  /** Matches SKUs containing this text (the API's sku filter); pick the exact one from the result. */
  sku?: string;
  /** Guarded home page rows: only products the promotion guard allows (storefront plan §9.1). */
  promotable?: boolean;
};

export async function listProducts({
  page = 0,
  count = 24,
  store,
  category,
  manufacturer,
  name,
  keyword,
  sort,
  minPrice,
  maxPrice,
  inStock,
  sku,
  promotable,
}: ProductListParams = {}): Promise<ProductPage> {
  // Without this the list also returns products the pharmacy has hidden.
  const params: Record<string, number | string | boolean> = { page, count, available: true };
  if (store !== undefined) params.store = store;
  if (category) params.category = category;
  if (manufacturer) params.manufacturer = manufacturer;
  const search = name || keyword;
  if (search) params.name = search;
  if (sort) params.sort = sort;
  if (typeof minPrice === "number" && minPrice >= 0) params.minPrice = minPrice;
  if (typeof maxPrice === "number" && maxPrice >= 0) params.maxPrice = maxPrice;
  if (inStock) params.inStock = true;
  if (sku) params.sku = sku;
  if (promotable) params.promotable = true;
  const { data } = await api.get<ReadableProductList>("/api/v1/products", { params });
  return {
    total: data?.recordsTotal || 0,
    totalPages: data?.totalPages || 1,
    // ReadableList.number is how many rows this page holds, not the page index.
    page,
    products: normalizeProducts(data?.products),
  };
}

// A product opens by id (GET /api/v1/product/{id}) or by its friendly URL
// (GET /api/v1/product/friendly/{slug}). Both used to share /product/{x}, which the
// backend could not tell apart (plan module 2.6).
export function productPath(idOrSlug: string | number): string {
  const value = String(idOrSlug).trim();
  return /^\d+$/.test(value)
    ? `/api/v1/product/${value}`
    : `/api/v1/product/friendly/${encodeURIComponent(value)}`;
}

// Pass `store` to read the product in that store's catalogue (a store page), which
// overrides the store the request interceptor would otherwise pick.
export async function getProduct(
  idOrSlug: string | number,
  store?: string | number,
): Promise<NormalizedProduct | null> {
  const { data } = await api.get<ReadableProduct>(productPath(idOrSlug), storeParams(store));
  return normalizeProduct(data);
}

function storeParams(store?: string | number) {
  return store === undefined || store === "" ? undefined : { params: { store } };
}

// GET /api/v1/products/group/FEATURED_ITEM: the products the pharmacy featured in the admin.
// The group also returns products the pharmacy has since hidden, so those are dropped here.
export async function listFeatured(store: string | number, group = "FEATURED_ITEM"): Promise<NormalizedProduct[]> {
  // Guarded (storefront plan §9.1, S1): only products the pharmacy saved as not needing a prescription.
  const { data } = await api.get<ReadableProductList>(`/api/v1/products/group/${encodeURIComponent(group)}`, {
    params: { store, promotable: true },
  });
  return normalizeProducts((data?.products || []).filter((p) => p.available !== false));
}

// GET /api/v1/products/best-sellers?count=: products at least 5 customers ordered here in the last
// 90 days, promotable only; empty below that (storefront plan §7.3).
export async function listBestSellers(store: string, count = 10): Promise<NormalizedProduct[]> {
  const { data } = await api.get<ReadableProductList>("/api/v1/products/best-sellers", { params: { store, count } });
  return normalizeProducts(data?.products);
}

// GET /api/v1/product/{id}/related
// Response: List<ReadableProduct>
// GET /api/v1/auth/customer/frequent-products?store=: the signed-in customer's most ordered
// products at this pharmacy in the last 12 months, as sold now (customer frontend 6.5).
export async function getFrequentProducts(store: string, count = 8): Promise<{ product: NormalizedProduct; timesOrdered: number }[]> {
  const { data } = await api.get<{ product: ReadableProduct; timesOrdered: number; lastOrdered?: string }[]>(
    "/api/v1/auth/customer/frequent-products",
    { params: { store, count } },
  );
  return (Array.isArray(data) ? data : [])
    .map((item) => ({ product: normalizeProduct(item.product), timesOrdered: item.timesOrdered }))
    .filter((item): item is { product: NormalizedProduct; timesOrdered: number } => item.product !== null);
}

// GET /api/v1/manufacturer/{id}?store=: the brand's name and description at this store; another
// store's manufacturer answers 404 (customer frontend 5.7).
export async function getManufacturer(id: number | string, store: string): Promise<ReadableManufacturer | null> {
  try {
    const { data } = await api.get<ReadableManufacturer>(`/api/v1/manufacturer/${encodeURIComponent(String(id))}`, storeParams(store));
    return data ?? null;
  } catch {
    return null;
  }
}

/** A product's related products, or with BUNDLED_ITEM its "Bought together" list (storefront plan §8.8). */
export async function getRelated(
  id: string,
  store?: string | number,
  type: "RELATED_ITEM" | "BUNDLED_ITEM" = "RELATED_ITEM",
): Promise<NormalizedProduct[]> {
  try {
    const params = storeParams(store);
    const { data } = await api.get<ReadableProduct[]>(`/api/v1/product/${id}/related`, {
      ...params,
      params: { ...(params?.params || {}), ...(type === "BUNDLED_ITEM" ? { type } : {}) },
    });
    return normalizeProducts(data);
  } catch {
    return [];
  }
}

// POST /api/v1/search/autocomplete at a store: up to 15 names of its published products that
// match (release 0 left unpublished ones out). Errors are thrown, so the search box can say
// that suggestions are unavailable rather than that nothing matched.
export async function autocomplete(query: string, store?: string): Promise<string[]> {
  const { data } = await api.post<ValueList>("/api/v1/search/autocomplete", { query }, store ? { params: { store } } : undefined);
  return data?.values || [];
}

// Category and manufacturer lists are paged by the backend, 10 rows by default. These read
// every page, PAGE_SIZE rows at a time, up to MAX_PAGES, so a store with more than ten of
// either sees them all (plan module 2.9).
const PAGE_SIZE = 100;
const MAX_PAGES = 20;

async function readAllPages<T>(
  read: (page: number) => Promise<{ rows: T[]; totalPages?: number }>,
): Promise<T[]> {
  const rows: T[] = [];
  for (let page = 0; page < MAX_PAGES; page++) {
    const result = await read(page);
    rows.push(...result.rows);
    const totalPages = result.totalPages ?? 1;
    if (page + 1 >= totalPages || result.rows.length === 0) break;
  }
  return rows;
}

// GET /api/v1/category (list)
// The public list carries each category's count of published products (storefront plan R1).
export interface NormalizedCategory {
  /** Always set: a category without an id cannot be opened. */
  id: number;
  code: string | null | undefined;
  name: string | null | undefined;
  slug: string | null | undefined;
  children: ReadableCategory[];
  /** The uploaded picture's path on the API host, when the pharmacy added one (R1). */
  image?: string | null;
  description?: string | null;
  productCount?: number;
  parentId?: number | null;
}

export async function listCategories(storeCode?: string | number): Promise<NormalizedCategory[]> {
  const categories = await readAllPages<ReadableCategory>(async (page) => {
    const params: Record<string, string | number> = { page, count: PAGE_SIZE, filter: "visible" };
    if (storeCode !== undefined) params.store = storeCode;
    const { data } = await api.get<ReadableCategoryList>("/api/v1/category", { params });
    return { rows: data?.categories || [], totalPages: data?.totalPages };
  });
  return categories.flatMap((c) => (c.id === null || c.id === undefined ? [] : [{
    id: c.id,
    code: c.code,
    name: c?.description?.name || c.code,
    slug: c?.description?.friendlyUrl,
    children: c.children || [],
    image: c.image || null,
    description: c.description?.description || null,
    productCount: c.productCount,
    parentId: c.parent?.id ?? null,
  }]));
}

// GET /api/v1/category/id/{id}: one category of the store, for a category page's metadata.
export async function getCategory(id: number, storeCode: string): Promise<ReadableCategory | null> {
  const { data } = await api.get<ReadableCategory>(`/api/v1/category/id/${id}`, { params: { store: storeCode } });
  return data && typeof data.id === "number" ? data : null;
}

// GET /api/v1/manufacturers
export async function listManufacturers(store?: string | number): Promise<{ id: number | null | undefined; code: string | null | undefined; name: string | null | undefined; image?: string | null }[]> {
  try {
    const manufacturers = await readAllPages<ReadableManufacturer>(async (page) => {
      const { data } = await api.get<ReadableManufacturerList>("/api/v1/manufacturers", {
        params: store === undefined ? { page, count: PAGE_SIZE } : { page, count: PAGE_SIZE, store },
      });
      return { rows: data?.manufacturers || [], totalPages: data?.totalPages };
    });
    return manufacturers.map((m) => ({
      id: m.id,
      code: m.code,
      name: m?.description?.name || m.code,
      image: m.image || null,
    }));
  } catch {
    return [];
  }
}

// GET /api/v1/product/{id}/reviews
// Response: List<ReadablePublicReview>, safe fields only (storefront plan R0)
export async function listReviews(id: string, store?: string | number): Promise<ReadablePublicReview[]> {
  try {
    const { data } = await api.get<ReadablePublicReview[]>(`/api/v1/product/${id}/reviews`, storeParams(store));
    return Array.isArray(data) ? data : [];
  } catch {
    return [];
  }
}

export interface ProductReviewPage {
  reviews: ReadablePublicReview[];
  /** Reviews on every page, from the X-Total-Count header (ADR 0050). */
  total: number;
}

// GET /api/v1/product/{id}/reviews?page=&count= : one page, newest first, with the total in the
// X-Total-Count header. Without page and count the API still answers every review (listReviews).
export async function listReviewPage(id: string, store: string, page: number, count: number): Promise<ProductReviewPage> {
  const response = await api.get<ReadablePublicReview[]>(`/api/v1/product/${id}/reviews`, { params: { store, page, count } });
  const reviews = Array.isArray(response.data) ? response.data : [];
  const header = Number(response.headers?.["x-total-count"]);
  return { reviews, total: Number.isFinite(header) && header >= 0 ? header : reviews.length };
}

export interface ProductPage {
  total: number;
  totalPages: number;
  page: number;
  products: NormalizedProduct[];
}

export interface NormalizedProduct {
  /** Every picture of the product, the main one first. */
  images?: string[];
  /** Always set: a product without an id cannot be opened, saved or put in a cart. */
  id: number;
  sku: string | null | undefined;
  slug: string;
  name: string;
  brand: string;
  manufacturer: string;
  image: string | null;
  price: number;
  mrp: number;
  discount: number;
  /** The average review score, or null while the product has no reviews. */
  rating: number | null;
  reviews: number;
  pack: string;
  /** What one item is (units plan, phase 5); shown with soldAsText, else `pack`. */
  soldAs?: ReadableSoldAs | null;
  composition: string;
  uses: string;
  /** Empty: the backend has no dosage or side-effect fields, and none is made up here. */
  dosage: string;
  sideEffects: string;
  rx: boolean;
  category: string;
  concern: string | null;
  inStock: boolean;
  /**
   * The store's stock count, used only to choose a label such as "Only a few left" (ADR 0022);
   * the storefront never shows the number. Null when the backend sent none.
   */
  stock: number | null;
  fastDelivery: boolean;
  isLive: boolean;
  /** The store's drug schedule code (ADR 0021), for example "H1"; null when none is set. */
  drugSchedule?: string | null;
  /** True when the store saved pharmacy details for the product, so "no prescription" is a real answer (6.3). */
  pharmacySaved?: boolean;
  /** The manufacturer's id and code at this store, for its card and the brand filter. */
  manufacturerId?: number | null;
  manufacturerCode?: string | null;
  /** The product description as plain text. */
  description?: string;
  /** The product's highlights, one point each (customer frontend 5.5). */
  highlights?: string[];
  /** Specifications rows with real values only (customer frontend 5.8). */
  specifications?: SpecRow[];
}

function normalizeProducts(list: ReadableProduct[] | null | undefined): NormalizedProduct[] {
  return (list || [])
    .map(normalizeProduct)
    .filter((p): p is NormalizedProduct => p !== null);
}

/** Parse a display price such as "₹1,200.50" into 1200.5. */
function parseDisplayPrice(value: string): number {
  return parseFloat(value.replace(/[^\d.]/g, ""));
}

/**
 * True when a product that can still be bought is at or below the store's low-stock level
 * (ADR 0022). The storefront shows a label, never the count. No level set, or no count sent,
 * means no label.
 */
export function isLowStock(stock: number | null, lowStockThreshold: number | null | undefined): boolean {
  if (stock == null || lowStockThreshold == null) return false;
  return stock > 0 && stock <= lowStockThreshold;
}

// ReadableProduct has no inventory, product specification "dimensions" or image "path":
// those reads were always empty and are gone; the result is unchanged.
export function normalizeProduct(p: ReadableProduct | null | undefined): NormalizedProduct | null {
  if (!p || p.id === null || p.id === undefined) return null;
  const desc = p.description || {};
  const price = p.finalPrice ? parseDisplayPrice(p.finalPrice) : (p.price ?? 0);
  const mrp = p.originalPrice ? parseDisplayPrice(p.originalPrice) : price;
  const discount = mrp > price ? Math.round(((mrp - price) / mrp) * 100) : 0;
  return {
    id: p.id,
    sku: p.sku,
    slug: desc.friendlyUrl || `product-${p.id}`,
    name: desc.name || msg("Unnamed product"),
    brand: p.manufacturer?.description?.name || p.manufacturer?.code || "",
    manufacturer: p.manufacturer?.description?.name || msg("Unknown"),
    image: fixImageUrl(p.image?.imageUrl || p.images?.[0]?.imageUrl),
    images: [
      ...new Set(
        [p.image?.imageUrl, ...(p.images || []).map((picture) => picture.imageUrl)]
          .map((url) => fixImageUrl(url))
          .filter((url): url is string => Boolean(url)),
      ),
    ],
    price: price || 0,
    mrp: mrp || 0,
    discount,
    rating: p.ratingCount && typeof p.rating === "number" ? p.rating : null,
    reviews: p.ratingCount || 0,
    pack: desc.title || "",
    soldAs: p.soldAs ?? null,
    // The pharmacy composition (ADR 0021) when the store saved one, else the description as before.
    composition: p.pharmacy?.composition || desc.description || "",
    uses: desc.metaDescription || desc.description || "",
    dosage: "",
    sideEffects: "",
    // Set by the store on the product's pharmacy details (ADR 0021); no details means not marked.
    rx: p.pharmacy?.prescriptionRequired === true,
    category: "otc",
    concern: null,
    // canBePurchased is the backend's "stock above zero and on sale". The product's "available"
    // flag only says it is listed, so it no longer makes a product with no stock read as in stock.
    inStock: p.canBePurchased ?? (p.quantity ?? 0) > 0,
    stock: typeof p.quantity === "number" ? p.quantity : null,
    fastDelivery: false,
    isLive: true,
    drugSchedule: p.pharmacy?.drugSchedule?.trim() || null,
    pharmacySaved: Boolean(p.pharmacy),
    manufacturerId: p.manufacturer?.id ?? null,
    manufacturerCode: p.manufacturer?.code ?? null,
    description: plainText(desc.description),
    highlights: highlightPoints(desc.highlights),
    specifications: specificationRows(p),
  };
}
