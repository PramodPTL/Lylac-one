import api from "@/lib/api";

const LS_CODE = "lylac-cart-code";

export const cartCodeStore = {
  get: () =>
    typeof window !== "undefined" ? window.localStorage.getItem(LS_CODE) : null,

  set: (code) => {
    if (typeof window !== "undefined" && code) {
      window.localStorage.setItem(LS_CODE, code);
    }
  },

  clear: () => {
    if (typeof window !== "undefined") {
      window.localStorage.removeItem(LS_CODE);
    }
  },
};

// Validate SKU and create the common cart item payload.
// IMPORTANT: product must be a SKU, not the database product ID.
const getCartItemPayload = ({
  productSku,
  quantity = 1,
  attributes = [{ id: 0 }],
}) => {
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

// POST /api/v1/cart
// Create a new cart with one product.
export async function createCart({
  productSku,
  quantity = 1,
  attributes = [{ id: 0 }],
}) {
  const body = getCartItemPayload({
    productSku,
    quantity,
    attributes,
  });

  const { data } = await api.post("/api/v1/cart", body);

  if (data?.code) {
    cartCodeStore.set(data.code);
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
}) {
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
    });
  }

  const { data } = await api.put(
    `/api/v1/cart/${encodeURIComponent(cartCode)}`,
    body,
  );

  return data;
}

// GET /api/v1/cart/{code}
export async function getCart(code) {
  const cartCode = code || cartCodeStore.get();

  if (!cartCode) return null;

  const { data } = await api.get(
    `/api/v1/cart/${encodeURIComponent(cartCode)}`,
  );

  return data;
}

// DELETE /api/v1/cart/{code}/product/{sku}
export async function removeCartItem({ code, sku }) {
  const cartCode = code || cartCodeStore.get();

  if (!cartCode) return null;

  if (!sku) {
    throw new Error("Product SKU is required to remove a cart item.");
  }

  const { data } = await api.delete(
    `/api/v1/cart/${encodeURIComponent(cartCode)}/product/${encodeURIComponent(sku)}`,
  );

  return data;
}

// POST /api/v1/cart/{code}/promo/{promo}
export async function applyPromo({ code, promo }) {
  const cartCode = code || cartCodeStore.get();

  if (!cartCode) {
    throw new Error("No cart exists. Add a product first.");
  }

  if (!promo) {
    throw new Error("Promo code is required.");
  }

  const { data } = await api.post(
    `/api/v1/cart/${encodeURIComponent(cartCode)}/promo/${encodeURIComponent(promo)}`,
  );

  return data;
}

// GET /api/v1/cart/{code}/total
export async function getCartTotal(code) {
  const cartCode = code || cartCodeStore.get();

  if (!cartCode) return null;

  const { data } = await api.get(
    `/api/v1/cart/${encodeURIComponent(cartCode)}/total`,
  );

  return data;
}

// GET /api/v1/auth/customer/cart
// Get cart for authenticated customer.
export async function getAuthCart() {
  const { data } = await api.get("/api/v1/auth/customer/cart");

  return data;
}
