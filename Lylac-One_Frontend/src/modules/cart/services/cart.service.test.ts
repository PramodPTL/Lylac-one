import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import api from "@/lib/api";
import {
  applyPromo,
  cartCodeStore,
  cartStoreCode,
  cartStoreParams,
  createCart,
  getCart,
  removeCartItem,
  updateCartItem,
} from "./cart.service";

beforeEach(() => window.localStorage.clear());
afterEach(() => vi.restoreAllMocks());

describe("cart code and store", () => {
  it("remembers the cart and its store until the cart is cleared", () => {
    cartCodeStore.set("c-1");
    cartStoreCode.set("pharma-a");
    expect(cartCodeStore.get()).toBe("c-1");
    expect(cartStoreParams()).toEqual({ store: "pharma-a" });

    cartCodeStore.clear();
    expect(cartCodeStore.get()).toBeNull();
    expect(cartStoreCode.get()).toBeNull();
  });

  it("ignores an empty code or store", () => {
    cartCodeStore.set(null);
    cartStoreCode.set("");
    expect(cartCodeStore.get()).toBeNull();
    expect(cartStoreParams()).toBeUndefined();
  });

  it("sends the store a call names over the store the cart was made in", () => {
    cartStoreCode.set("pharma-a");
    expect(cartStoreParams("pharma-b")).toEqual({ store: "pharma-b" });
  });
});

describe("createCart", () => {
  it("posts the SKU and keeps the new cart's code and store", async () => {
    const post = vi.spyOn(api, "post").mockResolvedValue({ data: { code: "c-9" } });
    await createCart({ productSku: " PARA-500 ", quantity: 2, store: "pharma-a" });

    expect(post.mock.calls[0][0]).toBe("/api/v1/cart");
    expect(post.mock.calls[0][1]).toEqual({ attributes: [{ id: 0 }], product: "PARA-500", quantity: 2 });
    expect(post.mock.calls[0][2]?.params).toEqual({ store: "pharma-a" });
    expect(cartCodeStore.get()).toBe("c-9");
    expect(cartStoreCode.get()).toBe("pharma-a");
  });

  it("refuses a missing SKU before calling the API", async () => {
    const post = vi.spyOn(api, "post");
    await expect(createCart({ productSku: "  " })).rejects.toThrow("Invalid product SKU");
    expect(post).not.toHaveBeenCalled();
  });
});

describe("updateCartItem", () => {
  it("makes a cart when there is none yet", async () => {
    const post = vi.spyOn(api, "post").mockResolvedValue({ data: { code: "c-new" } });
    const put = vi.spyOn(api, "put");
    await updateCartItem({ productSku: "PARA-500" });

    expect(post).toHaveBeenCalledTimes(1);
    expect(put).not.toHaveBeenCalled();
    expect(cartCodeStore.get()).toBe("c-new");
  });

  it("updates the remembered cart in its own store", async () => {
    cartCodeStore.set("c/1");
    cartStoreCode.set("pharma-a");
    const put = vi.spyOn(api, "put").mockResolvedValue({ data: { code: "c/1" } });
    await updateCartItem({ productSku: "PARA-500", quantity: 3 });

    expect(put.mock.calls[0][0]).toBe("/api/v1/cart/c%2F1");
    expect(put.mock.calls[0][1]).toMatchObject({ product: "PARA-500", quantity: 3 });
    expect(put.mock.calls[0][2]?.params).toEqual({ store: "pharma-a" });
  });
});

describe("getCart and removeCartItem", () => {
  it("return null without calling the API when there is no cart", async () => {
    const get = vi.spyOn(api, "get");
    const del = vi.spyOn(api, "delete");
    expect(await getCart()).toBeNull();
    expect(await removeCartItem({ sku: "PARA-500" })).toBeNull();
    expect(get).not.toHaveBeenCalled();
    expect(del).not.toHaveBeenCalled();
  });

  it("read and change the remembered cart", async () => {
    cartCodeStore.set("c-1");
    const get = vi.spyOn(api, "get").mockResolvedValue({ data: { code: "c-1" } });
    const del = vi.spyOn(api, "delete").mockResolvedValue({ data: { code: "c-1" } });

    expect(await getCart()).toEqual({ code: "c-1" });
    expect(get.mock.calls[0][0]).toBe("/api/v1/cart/c-1");

    await removeCartItem({ sku: "A B" });
    expect(del.mock.calls[0][0]).toBe("/api/v1/cart/c-1/product/A%20B");
  });

  it("asks for a SKU to remove", async () => {
    cartCodeStore.set("c-1");
    await expect(removeCartItem({ sku: "" })).rejects.toThrow("SKU is required");
  });
});

describe("applyPromo", () => {
  it("needs a cart and a code", async () => {
    await expect(applyPromo({ promo: "SAVE10" })).rejects.toThrow("No cart exists");
    cartCodeStore.set("c-1");
    await expect(applyPromo({ promo: "" })).rejects.toThrow("Promo code is required");
  });

  it("posts the code to the cart", async () => {
    cartCodeStore.set("c-1");
    const post = vi.spyOn(api, "post").mockResolvedValue({ data: { code: "c-1" } });
    await applyPromo({ promo: "SAVE10", store: "pharma-a" });
    expect(post.mock.calls[0][0]).toBe("/api/v1/cart/c-1/promo/SAVE10");
    expect(post.mock.calls[0][2]?.params).toEqual({ store: "pharma-a" });
  });
});
