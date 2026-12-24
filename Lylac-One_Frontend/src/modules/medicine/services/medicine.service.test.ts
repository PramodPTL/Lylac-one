import { afterEach, describe, expect, it, vi } from "vitest";
import api from "@/lib/api";
import { getProduct, isLowStock, normalizeProduct } from "./medicine.service";
import type { ReadableProduct } from "@/types/api";

describe("normalizeProduct", () => {
  it("returns null for no product", () => {
    expect(normalizeProduct(null)).toBeNull();
    // A product without an id cannot be opened or bought, so it is left out of lists.
    expect(normalizeProduct({ price: 10 } as unknown as ReadableProduct)).toBeNull();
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

describe("stock (ADR 0022)", () => {
  const product = (extra: Record<string, unknown>) =>
    normalizeProduct({ id: 1, price: 10, ...extra } as unknown as ReadableProduct)!;

  it("goes by canBePurchased, not the listed flag", () => {
    expect(product({ available: true, quantity: 0, canBePurchased: false }).inStock).toBe(false);
    expect(product({ available: true, quantity: 4, canBePurchased: true }).inStock).toBe(true);
  });

  it("falls back to the count when canBePurchased is missing", () => {
    expect(product({ available: true, quantity: 0 }).inStock).toBe(false);
    expect(product({ quantity: 3 }).inStock).toBe(true);
  });

  it("keeps the count, or null when none came", () => {
    expect(product({ quantity: 3 }).stock).toBe(3);
    expect(product({}).stock).toBeNull();
  });

  it("marks a prescription medicine from the store's pharmacy details only", () => {
    expect(product({ pharmacy: { prescriptionRequired: true } }).rx).toBe(true);
    expect(product({ pharmacy: { prescriptionRequired: false } }).rx).toBe(false);
    expect(product({}).rx).toBe(false);
  });

  it("prefers the pharmacy composition over the description", () => {
    const description = { description: "Pain relief tablets" };
    expect(product({ description, pharmacy: { composition: "Paracetamol 500 mg" } }).composition).toBe(
      "Paracetamol 500 mg",
    );
    expect(product({ description, pharmacy: { composition: null } }).composition).toBe("Pain relief tablets");
  });

  it("calls stock low only at or below the store's level", () => {
    expect(isLowStock(3, 5)).toBe(true);
    expect(isLowStock(5, 5)).toBe(true);
    expect(isLowStock(6, 5)).toBe(false);
    expect(isLowStock(0, 5)).toBe(false);
    expect(isLowStock(3, null)).toBe(false);
    expect(isLowStock(null, 5)).toBe(false);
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

describe('list calls (plan module 2.9)', () => {
  it('returns the requested page, not the row count', async () => {
    const { vi } = await import('vitest');
    const { default: api } = await import('@/lib/api');
    const { listProducts } = await import('./medicine.service');
    const get = vi.spyOn(api, 'get').mockResolvedValue({
      data: { products: [], recordsTotal: 60, totalPages: 3, number: 24 },
    });
    const page = await listProducts({ page: 2 });
    expect(page.page).toBe(2);
    expect(page.totalPages).toBe(3);
    get.mockRestore();
  });

  it('asks only for what the pharmacy shows: products on sale and visible categories', async () => {
    const { vi } = await import('vitest');
    const { default: api } = await import('@/lib/api');
    const { listProducts, listCategories } = await import('./medicine.service');
    const get = vi.spyOn(api, 'get').mockResolvedValue({ data: {} });
    await listProducts({ store: 'CITYCARE' });
    await listCategories('CITYCARE');
    expect(get.mock.calls[0][1]?.params).toMatchObject({ available: true });
    expect(get.mock.calls[1][1]?.params).toMatchObject({ filter: 'visible' });
    get.mockRestore();
  });

  it('sends sort, price range and stock filters only when set (Phase 1, 1.2 and 1.3)', async () => {
    const { vi } = await import('vitest');
    const { default: api } = await import('@/lib/api');
    const { listProducts } = await import('./medicine.service');
    const get = vi.spyOn(api, 'get').mockResolvedValue({ data: {} });
    await listProducts({ store: 'CITYCARE', sort: 'price_asc', minPrice: 50, maxPrice: 500, inStock: true });
    await listProducts({ store: 'CITYCARE' });
    expect(get.mock.calls[0][1]?.params).toMatchObject({ sort: 'price_asc', minPrice: 50, maxPrice: 500, inStock: true });
    const plain = get.mock.calls[1][1]?.params as Record<string, unknown>;
    expect(plain).not.toHaveProperty('sort');
    expect(plain).not.toHaveProperty('minPrice');
    expect(plain).not.toHaveProperty('maxPrice');
    expect(plain).not.toHaveProperty('inStock');
    get.mockRestore();
  });

  it('asks the store for suggestions and reports a failure (Phase 1, 1.1)', async () => {
    const { vi } = await import('vitest');
    const { default: api } = await import('@/lib/api');
    const { autocomplete } = await import('./medicine.service');
    const post = vi.spyOn(api, 'post').mockResolvedValueOnce({ data: { values: ['Paracetamol 500'] } });
    await expect(autocomplete('para', 'CITYCARE')).resolves.toEqual(['Paracetamol 500']);
    expect(post.mock.calls[0][0]).toBe('/api/v1/search/autocomplete');
    expect(post.mock.calls[0][1]).toEqual({ query: 'para' });
    expect(post.mock.calls[0][2]?.params).toEqual({ store: 'CITYCARE' });
    post.mockRejectedValueOnce(new Error('down'));
    await expect(autocomplete('para', 'CITYCARE')).rejects.toThrow('down');
    post.mockRestore();
  });

  it('sends a SKU filter only when set (Phase 4, 4.1 reorder check)', async () => {
    const { vi } = await import('vitest');
    const { default: api } = await import('@/lib/api');
    const { listProducts } = await import('./medicine.service');
    const get = vi.spyOn(api, 'get').mockResolvedValue({ data: {} });
    await listProducts({ store: 'CITYCARE', sku: 'PARA-500' });
    await listProducts({ store: 'CITYCARE' });
    expect(get.mock.calls[0][1]?.params).toMatchObject({ sku: 'PARA-500' });
    expect(get.mock.calls[1][1]?.params as Record<string, unknown>).not.toHaveProperty('sku');
    get.mockRestore();
  });

  it('reads every page of categories', async () => {
    const { vi } = await import('vitest');
    const { default: api } = await import('@/lib/api');
    const { listCategories } = await import('./medicine.service');
    const get = vi.spyOn(api, 'get').mockImplementation(async (_url, config) => {
      const page = (config?.params as { page: number }).page;
      return { data: { categories: [{ id: page, code: `c${page}` }], totalPages: 3 } };
    });
    const categories = await listCategories('DEFAULT');
    expect(categories.map((c) => c.code)).toEqual(['c0', 'c1', 'c2']);
    expect(get).toHaveBeenCalledTimes(3);
    get.mockRestore();
  });

  it('leaves out a category that has no id', async () => {
    const { vi } = await import('vitest');
    const { default: api } = await import('@/lib/api');
    const { listCategories } = await import('./medicine.service');
    const get = vi.spyOn(api, 'get').mockResolvedValue({
      data: { categories: [{ id: 4, code: 'kept' }, { code: 'no-id' }], totalPages: 1 },
    });
    const categories = await listCategories('DEFAULT');
    expect(categories.map((c) => c.code)).toEqual(['kept']);
    expect(get.mock.calls[0][1]?.params).toMatchObject({ page: 0, count: 100, store: 'DEFAULT' });
    get.mockRestore();
  });

  it('reads every page of manufacturers and gives an empty list on error', async () => {
    const { vi } = await import('vitest');
    const { default: api } = await import('@/lib/api');
    const { listManufacturers } = await import('./medicine.service');
    const get = vi.spyOn(api, 'get').mockImplementation(async (_url, config) => {
      const page = (config?.params as { page: number }).page;
      return { data: { manufacturers: [{ id: page, code: `m${page}` }], totalPages: 2 } };
    });
    expect((await listManufacturers()).map((m) => m.code)).toEqual(['m0', 'm1']);
    get.mockRejectedValue(new Error('down'));
    expect(await listManufacturers()).toEqual([]);
    get.mockRestore();
  });
});

describe("getProduct", () => {
  afterEach(() => vi.restoreAllMocks());

  it("asks for the product in the store a store page names", async () => {
    const get = vi.spyOn(api, "get").mockResolvedValue({ data: { id: 3, price: 5 } });
    await getProduct("paracetamol-500", "CITYCARE");
    expect(get).toHaveBeenCalledWith("/api/v1/product/friendly/paracetamol-500", { params: { store: "CITYCARE" } });
  });

  it("leaves the store to the request defaults when none is given", async () => {
    const get = vi.spyOn(api, "get").mockResolvedValue({ data: { id: 3, price: 5 } });
    await getProduct(3);
    expect(get).toHaveBeenCalledWith("/api/v1/product/3", undefined);
  });
});
