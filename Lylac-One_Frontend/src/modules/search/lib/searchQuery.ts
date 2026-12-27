import { PRODUCT_SORTS, type ProductSortValue } from "@/modules/store/lib/listQuery";
import { PRICE_SLIDER_MAX } from "./filterProducts";

// The marketplace search kept in the address (ADR 0050): /?view=search&q=&inStock=&minPrice=&maxPrice=&sort=
// so a reload, the back button and a shared link show the same search. The name, stock, price and
// sort go to the API; prescription and discount are applied to the pages already loaded, because
// the API has no such filters.

export interface SearchState {
  q: string;
  inStock: boolean;
  /** Whole rupees; 0 and the top of the slider mean no limit. */
  minPrice: number;
  maxPrice: number;
  sort: ProductSortValue | "";
}

export const DEFAULT_SEARCH: SearchState = { q: "", inStock: true, minPrice: 0, maxPrice: PRICE_SLIDER_MAX, sort: "" };

/** How many products one page of results asks for. */
export const SEARCH_PAGE = 24;

type Param = string | null | undefined;

function rupees(raw: Param, fallback: number): number {
  const value = Number.parseInt((raw || "").trim(), 10);
  return Number.isFinite(value) && value >= 0 && value <= PRICE_SLIDER_MAX ? value : fallback;
}

/** Reads the address. Values that are not valid fall back to the defaults. */
export function parseSearchState(get: (key: string) => Param): SearchState {
  const sort = (get("sort") || "").trim();
  let minPrice = rupees(get("minPrice"), 0);
  let maxPrice = rupees(get("maxPrice"), PRICE_SLIDER_MAX);
  if (minPrice > maxPrice) {
    minPrice = 0;
    maxPrice = PRICE_SLIDER_MAX;
  }
  return {
    q: (get("q") || "").trim().slice(0, 100),
    // in stock is on unless the address turns it off
    inStock: get("inStock") !== "false",
    minPrice,
    maxPrice,
    sort: (PRODUCT_SORTS as readonly string[]).includes(sort) ? (sort as ProductSortValue) : "",
  };
}

/** The address of the search screen; defaults stay out of it. */
export function searchHref(state: SearchState): string {
  const params = new URLSearchParams({ view: "search" });
  if (state.q.trim()) params.set("q", state.q.trim());
  if (!state.inStock) params.set("inStock", "false");
  if (state.minPrice > 0) params.set("minPrice", String(state.minPrice));
  if (state.maxPrice < PRICE_SLIDER_MAX) params.set("maxPrice", String(state.maxPrice));
  if (state.sort) params.set("sort", state.sort);
  return `/?${params.toString()}`;
}

/** The API filters of a search; the top of the slider means "this much or more", so no maximum. */
export function searchApiFilters(state: SearchState): {
  name?: string;
  inStock?: boolean;
  minPrice?: number;
  maxPrice?: number;
  sort?: ProductSortValue;
} {
  return {
    name: state.q.trim() || undefined,
    inStock: state.inStock || undefined,
    minPrice: state.minPrice > 0 ? state.minPrice : undefined,
    maxPrice: state.maxPrice < PRICE_SLIDER_MAX ? state.maxPrice : undefined,
    sort: state.sort || undefined,
  };
}
