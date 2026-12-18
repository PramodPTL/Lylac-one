import { describe, expect, it } from "vitest";
import { normalizeProduct } from "./medicine.service";
import type { ReadableProduct } from "@/types/api";

describe("normalizeProduct", () => {
  it("returns null for no product", () => {
    expect(normalizeProduct(null)).toBeNull();
  });

  it("reads prices from the formatted strings and works out the discount", () => {
    const product = {
      id: 7,
      sku: "PARA-500",
      price: 40,
      finalPrice: "₹36.00",
      originalPrice: "₹40.00",
      description: { name: "Paracetamol 500 mg", friendlyUrl: "paracetamol-500" },
    } as unknown as ReadableProduct;
    const normalized = normalizeProduct(product)!;
    expect(normalized.price).toBe(36);
    expect(normalized.slug).toBe("paracetamol-500");
    expect(normalized.name).toBe("Paracetamol 500 mg");
  });

  it("falls back to a slug from the id when the product has no friendly URL", () => {
    const normalized = normalizeProduct({ id: 9, price: 10 } as unknown as ReadableProduct)!;
    expect(normalized.slug).toBe("product-9");
    expect(normalized.price).toBe(10);
  });
});

describe('productPath (plan module 2.6)', () => {
  it('opens a number by id and anything else by friendly URL', async () => {
    const { productPath } = await import('./medicine.service');
    expect(productPath(42)).toBe('/api/v1/product/42');
    expect(productPath('42')).toBe('/api/v1/product/42');
    expect(productPath('paracetamol-500')).toBe('/api/v1/product/friendly/paracetamol-500');
    expect(productPath('a b')).toBe('/api/v1/product/friendly/a%20b');
  });
});
