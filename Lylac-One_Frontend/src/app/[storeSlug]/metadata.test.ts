import { describe, expect, it, vi } from "vitest";

const loader = vi.hoisted(() => ({
  loadStoreBySlug: vi.fn(async () => ({
    name: "City Care",
    slug: "city-care",
    code: "CITY",
    configuration: { seo: { canonicalUrl: "https://citycare.example.in/" } },
  })),
  loadStoreProduct: vi.fn(),
  loadStoreCategory: vi.fn(async () => ({ id: 2, description: { name: "Pain relief" } })),
  requestOrigin: vi.fn(async () => "https://shop.example.in"),
}));
vi.mock("next/headers", () => ({ cookies: async () => new Map(), headers: async () => new Headers() }));
vi.mock("./storeLoader", () => loader);
vi.mock("@/modules/store/components/StoreShell", () => ({ StoreShell: () => null }));
vi.mock("@/modules/store/components/StoreHome", () => ({ StoreHome: () => null }));
vi.mock("@/modules/store/components/StoreCategoryPage", () => ({ StoreCategoryPage: () => null }));
vi.mock("@/modules/store/components/StoreCategoriesPage", () => ({ StoreCategoriesPage: () => null }));
vi.mock("@/modules/store/components/StoreSearchPage", () => ({ StoreSearchPage: () => null }));

import { generateMetadata as layoutMetadata } from "./layout";
import { generateMetadata as homeMetadata } from "./page";
import { generateMetadata as categoriesMetadata } from "./categories/page";
import { generateMetadata as categoryMetadata } from "./category/[categoryId]/page";
import { generateMetadata as searchMetadata } from "./search/page";

const params = { params: Promise.resolve({ storeSlug: "city-care" }) };

describe("the store's canonical address", () => {
  it("belongs to the home page only, so product and category pages do not inherit it", async () => {
    expect((await layoutMetadata(params)).alternates).toBeUndefined();
    expect((await homeMetadata(params)).alternates).toEqual({ canonical: "https://citycare.example.in/" });
  });
});

describe("page titles inside a store", () => {
  it("name the page only, because the layout's template adds the store", async () => {
    expect((await layoutMetadata(params)).title).toMatchObject({ template: "%s | City Care" });
    expect((await categoriesMetadata(params)).title).toBe("All categories");
    const category = (query: { page?: string }) => categoryMetadata({
      params: Promise.resolve({ storeSlug: "city-care", categoryId: "2" }), searchParams: Promise.resolve(query),
    });
    expect((await category({})).title).toBe("Pain relief");
    expect((await category({ page: "2" })).title).toBe("Pain relief (Page 2)");
    // shared links have no template
    expect((await category({})).openGraph?.title).toBe("Pain relief | City Care");
  });

  it("keep search results out of search engines", async () => {
    expect(await searchMetadata()).toEqual({ title: "Search", robots: { index: false } });
  });
});
