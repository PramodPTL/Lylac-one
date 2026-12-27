import { msg } from "@/i18n/translate";

// The filters, sort and page of a store's product list, kept in the address so they survive
// a reload, the back button and a shared link (customer frontend Phase 1, 1.2 and 1.3).
// One helper owns the address format; components never build these query strings themselves.

export const PRODUCT_SORTS = ["price_asc", "price_desc", "newest"] as const;
export type ProductSortValue = (typeof PRODUCT_SORTS)[number];

export const SORT_LABELS: Record<ProductSortValue | "", string> = {
  "": msg("Recommended"),
  price_asc: msg("Price: low to high"),
  price_desc: msg("Price: high to low"),
  newest: msg("Newly added"),
};

export interface ListQuery {
  /** A brand (manufacturer) id, or "" for every brand. */
  brand: string;
  /** A category id; used on the search page only (a category page has it in its route). */
  category: string;
  /** Whole rupees, or null when not set. */
  minPrice: number | null;
  maxPrice: number | null;
  inStock: boolean;
  /** "" keeps the store's own order. */
  sort: ProductSortValue | "";
  /** Counted from 1 in the address. */
  page: number;
}

export const EMPTY_LIST_QUERY: ListQuery = {
  brand: "",
  category: "",
  minPrice: null,
  maxPrice: null,
  inStock: false,
  sort: "",
  page: 1,
};

type ParamValue = string | string[] | null | undefined;
export type ListSearchParams = Record<string, ParamValue>;

function first(value: ParamValue): string {
  const raw = Array.isArray(value) ? value[0] : value;
  return typeof raw === "string" ? raw.trim() : "";
}

function id(value: ParamValue): string {
  const raw = first(value);
  return /^\d{1,18}$/.test(raw) ? raw : "";
}

function price(value: ParamValue): number | null {
  const raw = first(value);
  if (!/^\d{1,7}(\.\d{1,2})?$/.test(raw)) return null;
  const amount = Number(raw);
  return Number.isFinite(amount) ? amount : null;
}

/** Reads the address. Values that are not valid are dropped, never sent to the API. */
export function parseListQuery(params: ListSearchParams): ListQuery {
  const pageRaw = Number.parseInt(first(params.page), 10);
  const sortRaw = first(params.sort);
  let minPrice = price(params.minPrice);
  let maxPrice = price(params.maxPrice);
  if (minPrice !== null && maxPrice !== null && minPrice > maxPrice) {
    // An impossible range (the API answers 400) keeps neither end.
    minPrice = null;
    maxPrice = null;
  }
  return {
    brand: id(params.brand),
    category: id(params.category),
    minPrice,
    maxPrice,
    inStock: first(params.inStock) === "true",
    sort: (PRODUCT_SORTS as readonly string[]).includes(sortRaw) ? (sortRaw as ProductSortValue) : "",
    page: Number.isFinite(pageRaw) && pageRaw > 0 ? pageRaw : 1,
  };
}

/** The address of a list with these settings; empty settings are left out. */
export function listQueryHref(base: string, query: ListQuery): string {
  const [path, existing] = base.split("?");
  const params = new URLSearchParams(existing);
  for (const key of ["brand", "category", "minPrice", "maxPrice", "inStock", "sort", "page"]) params.delete(key);
  if (query.brand) params.set("brand", query.brand);
  if (query.category) params.set("category", query.category);
  if (query.minPrice !== null) params.set("minPrice", String(query.minPrice));
  if (query.maxPrice !== null) params.set("maxPrice", String(query.maxPrice));
  if (query.inStock) params.set("inStock", "true");
  if (query.sort) params.set("sort", query.sort);
  if (query.page > 1) params.set("page", String(query.page));
  const text = params.toString();
  return text ? `${path}?${text}` : path;
}

/** Changes some settings; any change other than the page goes back to the first page. */
export function withListQuery(query: ListQuery, patch: Partial<ListQuery>): ListQuery {
  const changesFilter = Object.keys(patch).some((key) => key !== "page");
  return { ...query, ...patch, page: changesFilter ? 1 : (patch.page ?? query.page) };
}

/** Whether any filter (not sort or page) is set. */
export function hasFilters(query: ListQuery): boolean {
  return Boolean(query.brand || query.category || query.minPrice !== null || query.maxPrice !== null || query.inStock);
}

/** Checks a price range typed by the shopper; returns a message, or null when it can be sent. */
export function priceRangeError(min: string, max: string): string | null {
  const low = min.trim() === "" ? null : Number(min);
  const high = max.trim() === "" ? null : Number(max);
  if ((low !== null && (!Number.isFinite(low) || low < 0)) || (high !== null && (!Number.isFinite(high) || high < 0))) {
    return msg("Enter prices of 0 or more.");
  }
  if (low !== null && high !== null && low > high) return msg("The lowest price must not be above the highest.");
  return null;
}

/** The API parameters of these settings (the page is counted from 0 there). */
export function listQueryParams(query: ListQuery): {
  manufacturer?: string;
  category?: string;
  minPrice?: number;
  maxPrice?: number;
  inStock?: boolean;
  sort?: ProductSortValue;
  page: number;
} {
  return {
    manufacturer: query.brand || undefined,
    category: query.category || undefined,
    minPrice: query.minPrice ?? undefined,
    maxPrice: query.maxPrice ?? undefined,
    inStock: query.inStock || undefined,
    sort: query.sort || undefined,
    page: query.page - 1,
  };
}
