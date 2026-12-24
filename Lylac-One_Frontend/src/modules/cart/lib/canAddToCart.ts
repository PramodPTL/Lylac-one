// Whether a product can go into a pharmacy's cart from a listing, a product page or a reorder
// (customer frontend Phase 1, 1.4; reused by Phase 4 reorder and Phase 6a). The backend still
// decides: the cart refuses more than the stock (ShoppingCartFacadeImpl.requireStock).

export type AddRefusal = "out_of_stock" | "store_closed" | "not_orderable";

export interface AddableProduct {
  inStock: boolean;
  sku?: string | null;
  /** The store's stock count when the API sent one. */
  stock?: number | null;
}

export interface AddableStore {
  acceptingOrders?: boolean;
}

export function addRefusal(product: AddableProduct, store?: AddableStore | null): AddRefusal | null {
  if (store?.acceptingOrders === false) return "store_closed";
  if (product.sku !== undefined && !product.sku?.trim()) return "not_orderable";
  if (!product.inStock) return "out_of_stock";
  return null;
}

export function canAddToCart(product: AddableProduct, store?: AddableStore | null): boolean {
  return addRefusal(product, store) === null;
}

/**
 * The most of this product one cart line may hold, or null when the API sent no stock count.
 * The product's own order limits (quantityOrderMinimum/Maximum) are not used: the backend never
 * enforces them, and the product mappers default both to 1 (implementation-progress C7).
 */
export function maxCartQuantity(product: AddableProduct): number | null {
  return typeof product.stock === "number" && product.stock >= 0 ? product.stock : null;
}

/** Whether one more unit may be added to a line that already holds `inCart`. */
export function canAddOneMore(product: AddableProduct, inCart: number, store?: AddableStore | null): boolean {
  if (!canAddToCart(product, store)) return false;
  const max = maxCartQuantity(product);
  return max === null || inCart < max;
}

export const REFUSAL_MESSAGES: Record<AddRefusal, string> = {
  out_of_stock: "Out of stock",
  store_closed: "This pharmacy is not accepting orders right now",
  not_orderable: "This item cannot be ordered online yet",
};
