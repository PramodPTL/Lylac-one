import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

const loadStoreBySlug = vi.fn();
const listCategories = vi.fn();
const listProducts = vi.fn();

vi.mock("../storeLoader", () => ({ loadStoreBySlug: (slug: string) => loadStoreBySlug(slug) }));
vi.mock("@/modules/medicine/services/medicine.service", () => ({
  listCategories: (store: string) => listCategories(store),
  listProducts: (args: unknown) => listProducts(args),
}));

const { GET } = await import("./route");

const call = (storeSlug: string) =>
  GET(new Request("https://shop.example.test/x/sitemap.xml"), { params: Promise.resolve({ storeSlug }) });

beforeEach(() => vi.stubEnv("NEXT_PUBLIC_SITE_URL", ""));
afterEach(() => {
  vi.resetAllMocks();
  vi.unstubAllEnvs();
});

describe("store sitemap route", () => {
  it("answers 404 for a store that does not exist", async () => {
    loadStoreBySlug.mockResolvedValue(null);
    expect((await call("nowhere")).status).toBe(404);
  });

  it("answers 503 with Retry-After when the backend is down", async () => {
    loadStoreBySlug.mockRejectedValue(new Error("down"));
    const response = await call("pharma-a");
    expect(response.status).toBe(503);
    expect(response.headers.get("Retry-After")).toBe("3600");
  });

  it("lists the store's home, its information page, its categories and subcategories, and every product page", async () => {
    loadStoreBySlug.mockResolvedValue({ slug: "pharma-a", code: "PHA" });
    listCategories.mockResolvedValue([{ id: 1, children: [{ id: 2 }, { id: null }] }]);
    listProducts
      .mockResolvedValueOnce({ products: Array.from({ length: 100 }, (_, i) => ({ id: i, slug: `p-${i}` })), totalPages: 2 })
      .mockResolvedValueOnce({ products: [{ id: 200, slug: null }], totalPages: 2 });

    const response = await call("pharma-a");
    const xml = await response.text();

    expect(response.status).toBe(200);
    expect(listCategories).toHaveBeenCalledWith("PHA");
    expect(listProducts).toHaveBeenCalledTimes(2);
    expect(listProducts.mock.calls[1][0]).toMatchObject({ store: "PHA", page: 1, count: 100 });
    expect(xml).toContain("<loc>https://shop.example.test/pharma-a</loc>");
    expect(xml).toContain("/pharma-a/category/1</loc>");
    expect(xml).toContain("/pharma-a/category/2</loc>");
    expect(xml).toContain("/pharma-a/product/p-99</loc>");
    expect(xml).toContain("/pharma-a/product/product-200</loc>");
    expect(xml).toContain("/pharma-a/about</loc>");
    // home, the store information page (6.8), two categories and 101 products
    expect(xml.match(/<url>/g)).toHaveLength(1 + 1 + 2 + 101);
  });
});
