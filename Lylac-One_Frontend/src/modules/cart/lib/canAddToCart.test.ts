import { describe, expect, it } from "vitest";
import { addRefusal, canAddOneMore, canAddToCart, maxCartQuantity } from "./canAddToCart";

describe("can add to cart", () => {
  it("allows a product in stock at an open store", () => {
    expect(canAddToCart({ inStock: true, sku: "PCM", stock: 4 }, { acceptingOrders: true })).toBe(true);
  });

  it("names why an add is refused", () => {
    expect(addRefusal({ inStock: false, sku: "PCM" })).toBe("out_of_stock");
    expect(addRefusal({ inStock: true, sku: "PCM" }, { acceptingOrders: false })).toBe("store_closed");
    expect(addRefusal({ inStock: true, sku: "  " })).toBe("not_orderable");
    expect(addRefusal({ inStock: true })).toBeNull();
  });

  it("caps a line at the stock when the API sent it", () => {
    expect(maxCartQuantity({ inStock: true, stock: 3 })).toBe(3);
    expect(maxCartQuantity({ inStock: true, stock: null })).toBeNull();
    expect(canAddOneMore({ inStock: true, stock: 3 }, 2)).toBe(true);
    expect(canAddOneMore({ inStock: true, stock: 3 }, 3)).toBe(false);
    expect(canAddOneMore({ inStock: true }, 50)).toBe(true);
    expect(canAddOneMore({ inStock: false, stock: 3 }, 0)).toBe(false);
  });
});
