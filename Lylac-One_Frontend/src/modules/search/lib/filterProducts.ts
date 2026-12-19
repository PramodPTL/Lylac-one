import type { NormalizedProduct } from "@/modules/medicine/services/medicine.service";

/** The top of the price slider. It means "this much or more", not a price limit. */
export const PRICE_SLIDER_MAX = 500;

export interface SearchFilters {
  rx: boolean;
  inStock: boolean;
  priceRange: number[];
  discount: number;
}

/** The products the search screen shows for its filters. The backend already matched the name. */
export function filterProducts(products: NormalizedProduct[], filters: SearchFilters): NormalizedProduct[] {
  const [min, max] = filters.priceRange;
  return products.filter(
    (m) =>
      (!filters.rx || m.rx) &&
      (!filters.inStock || m.inStock) &&
      m.price >= min &&
      (max >= PRICE_SLIDER_MAX || m.price <= max) &&
      m.discount >= filters.discount,
  );
}
