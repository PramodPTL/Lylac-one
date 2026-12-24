import api, { sessionStore } from "@/lib/api";
import type {
  PersistableShoppingCartItem,
  ReadableAccountCart,
  ReadableClaimedCart,
  ReadableShoppingCart,
} from "@/types/api";

/**
 * Where cart calls go: a signed-in customer's carts belong to the account and are reached
 * through /api/v1/auth/cart; a guest's carts have no owner and use /api/v1/cart (ADR 0042).
 */
export const cartBase = () => (sessionStore.current() ? "/api/v1/auth/cart" : "/api/v1/cart");

const LS_CODE = "lylac-cart-code";
// A Shopizer cart belongs to one store. Remember which one, so every later
// call for this cart sends that store instead of the env default.
const LS_STORE = "lylac-cart-store";

export const cartStoreCode = {
  get: () =>
    typeof window !== "undefined" ? window.localStorage.getItem(LS_STORE) : null,
  set: (store: string | null | undefined) => {
    if (typeof window !== "undefined" && store) {
      window.localStorage.setItem(LS_STORE, String(store));
    }
  },
};

// ?store= for a cart call: the explicit store, else the store the cart was
// created in. Undefined leaves the api.ts default in place (marketplace views).
export function cartStoreParams(store?: string | null) {
  const code = store || cartStoreCode.get();
  return code ? { store: code } : undefined;
}

export const cartCodeStore = {
  get: () =>
    typeof window !== "undefined" ? window.localStorage.getItem(LS_CODE) : null,

  set: (code: string | null | undefined) => {
    if (typeof window !== "undefined" && code) {
      window.localStorage.setItem(LS_CODE, code);
    }
  },

  clear: () => {
    if (typeof window !== "undefined") {
      window.localStorage.removeItem(LS_CODE);
      window.localStorage.removeItem(LS_STORE);
    }
  },
};

// Validate SKU and create the common cart item payload.
// IMPORTANT: product must be a SKU, not the database product ID.
interface CartItemArgs {
  productSku: string;
  quantity?: number;
  attributes?: { id: number }[];
  store?: string;
}

const getCartItemPayload = ({
  productSku,
  quantity = 1,
  attributes = [{ id: 0 }],
}: CartItemArgs): PersistableShoppingCartItem => {
  if (typeof productSku !== "string" || !productSku.trim()) {
    throw new Error(
      `Invalid product SKU: ${productSku}. Pass the product SKU (e.g. "SAMPLE8"), not the product ID.`,
    );
  }

  return {
    attributes,
    product: productSku.trim(),
    quantity,
  };
};

// POST /api/v1/cart (signed in: POST /api/v1/auth/cart, which adds to the account's open cart)
// Create a new cart with one product.
export async function createCart({
  productSku,
  quantity = 1,
  attributes = [{ id: 0 }],
  store = undefined,
}: CartItemArgs): Promise<ReadableShoppingCart> {
  const body = getCartItemPayload({
    productSku,
    quantity,
    attributes,
  });

  const { data } = await api.post<ReadableShoppingCart>(cartBase(), body, {
    params: store ? { store } : undefined,
  });

  if (data?.code) {
    cartCodeStore.set(data.code);
    cartStoreCode.set(store);
  }

  return data;
}

// PUT /api/v1/cart/{code}
// Add/update a product in an existing cart.
export async function updateCartItem({
  code,
  productSku,
  quantity,
  attributes = [{ id: 0 }],
  store = undefined,
}: CartItemArgs & { code?: string | null }): Promise<ReadableShoppingCart> {
  const body = getCartItemPayload({
    productSku,
    quantity,
    attributes,
  });

  const cartCode = code || cartCodeStore.get();

  // Create a cart if one does not exist.
  if (!cartCode) {
    return createCart({
      productSku,
      quantity,
      attributes,
      store,
    });
  }

  const { data } = await api.put<ReadableShoppingCart>(
    `${cartBase()}/${encodeURIComponent(cartCode)}`,
    body,
    { params: cartStoreParams(store) },
  );

  return data;
}

// GET /api/v1/cart/{code}
export async function getCart(code?: string | null, store?: string): Promise<ReadableShoppingCart | null> {
  const cartCode = code || cartCodeStore.get();

  if (!cartCode) return null;

  const { data } = await api.get<ReadableShoppingCart>(
    `${cartBase()}/${encodeURIComponent(cartCode)}`,
    { params: cartStoreParams(store) },
  );

  return data;
}

// DELETE /api/v1/cart/{code}/product/{sku}
export async function removeCartItem({
  code,
  sku,
  store = undefined,
}: { code?: string | null; sku: string; store?: string }): Promise<ReadableShoppingCart | null> {
  const cartCode = code || cartCodeStore.get();

  if (!cartCode) return null;

  if (!sku) {
    throw new Error("Product SKU is required to remove a cart item.");
  }

  // Without body=true the backend answers 204 with no body, which read as "no cart" and
  // dropped the pharmacy's whole cart. An emptied cart still answers with no body: null.
  const { data } = await api.delete<ReadableShoppingCart | "">(
    `${cartBase()}/${encodeURIComponent(cartCode)}/product/${encodeURIComponent(sku)}`,
    { params: { ...cartStoreParams(store), body: true } },
  );

  return data || null;
}

// POST /api/v1/cart/{code}/promo/{promo}
export async function applyPromo({ code, promo, store }: { code?: string | null; promo: string; store?: string }): Promise<ReadableShoppingCart> {
  const cartCode = code || cartCodeStore.get();

  if (!cartCode) {
    throw new Error("No cart exists. Add a product first.");
  }

  if (!promo) {
    throw new Error("Promo code is required.");
  }

  const { data } = await api.post<ReadableShoppingCart>(
    `${cartBase()}/${encodeURIComponent(cartCode)}/promo/${encodeURIComponent(promo)}`,
    undefined,
    { params: cartStoreParams(store) },
  );

  return data;
}


// POST /api/v1/auth/cart/{code}/claim: at sign-in, the device's cart for a pharmacy becomes the
// account's, or is merged into the account's open cart there (quantities capped at stock).
export async function claimCart(code: string, store: string): Promise<ReadableClaimedCart> {
  const { data } = await api.post<ReadableClaimedCart>(
    `/api/v1/auth/cart/${encodeURIComponent(code)}/claim`,
    undefined,
    { params: { store } },
  );
  return data;
}

// GET /api/v1/auth/customer/carts: the account's open carts, one per pharmacy.
export async function listAccountCarts(): Promise<ReadableAccountCart[]> {
  const { data } = await api.get<ReadableAccountCart[]>("/api/v1/auth/customer/carts");
  return Array.isArray(data) ? data : [];
}
